from pathlib import Path
import json,re,struct,zipfile
root=Path(__file__).resolve().parents[1]
classpath=(root/'build/loom-cache/argFiles/runClient').read_text().splitlines()[1].strip('"')
jars=[zipfile.ZipFile(p) for p in classpath.split(';') if p.endswith('.jar') and Path(p).exists()]
def metadata(name):
    for jar in jars:
        try: data=jar.read(name+'.class');break
        except KeyError:continue
    else:raise KeyError(name)
    offset=8
    def u1():
        nonlocal offset
        v=data[offset];offset+=1;return v
    def u2():
        nonlocal offset
        v=struct.unpack_from('>H',data,offset)[0];offset+=2;return v
    def u4():
        nonlocal offset
        v=struct.unpack_from('>I',data,offset)[0];offset+=4;return v
    count=u2();cp=[None]*count;i=1
    while i<count:
        tag=u1()
        if tag==1:
            size=u2();cp[i]=data[offset:offset+size].decode('utf-8',errors='replace');offset+=size
        elif tag in (7,8,16,19,20):cp[i]=u2()
        elif tag in (3,4,9,10,11,12,17,18):offset+=4
        elif tag in (5,6):offset+=8;i+=1
        elif tag==15:offset+=3
        else:raise ValueError(tag)
        i+=1
    u2();u2();parent=u2();interfaces=u2();offset+=interfaces*2
    def table():
        nonlocal offset
        result={}
        for _ in range(u2()):
            u2();name=cp[u2()];desc=cp[u2()];result.setdefault(name,[]).append(desc)
            for _ in range(u2()):
                u2();size=u4();offset+=size
        return result
    fields=table();methods=table()
    return {'parent':cp[cp[parent]] if parent else None,'fields':fields,'methods':methods}
cache={}
def get(name):
    if name not in cache:cache[name]=metadata(name)
    return cache[name]
issues=[]
for p in (root/'src/legacy/java/dev/darkvisuals/mixin').rglob('*.java'):
    source=p.read_text(encoding='utf-8-sig')
    mixin=re.search(r'@Mixin\((?:value\s*=\s*)?([\w.]+)\.class',source)
    if not mixin:continue
    imports={i.rsplit('.',1)[-1]:i.replace('.','/') for i in re.findall(r'import ([\w.]+);',source)}
    target=mixin[1].split('.');name=imports.get(target[0],target[0].replace('.','/'))+'$'+'$'.join(target[1:]) if len(target)>1 else imports.get(target[0],target[0])
    try:meta=get(name)
    except KeyError:
        issues.append({'source':p.name,'target_missing':name});continue
    for match in re.finditer(r'method\s*=\s*("[^"]+"|\{[^}]+\})',source):
        for selector in re.findall(r'"([^"]+)"',match[1]):
            if selector=='*':continue
            method=selector.split('(')[0];desc=selector[len(method):]
            if method not in meta['methods'] or (desc and desc not in meta['methods'][method]):
                issues.append({'source':p.name,'method':selector,'available':meta['methods'].get(method,[]),'target':name})
    for shadow in re.finditer(r'@Shadow(?:\s+@Final)?\s+(?:(?:public|protected|private|final|static)\s+)*(?:[\w<>?.]+)\s+(\w+)\s*([;(])',source):
        field=shadow[1];kind='methods' if shadow[2]=='(' else 'fields'
        if field not in meta[kind]:issues.append({'source':p.name,'shadow':field,'target':name})
(root/'build/legacy-migration/hook-audit.json').write_text(json.dumps(issues,indent=2),encoding='utf-8')
print(json.dumps(issues,indent=2))
