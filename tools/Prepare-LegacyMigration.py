"""Compose source mappings by stable intermediary IDs, then prepare Mercury inputs."""
from pathlib import Path
import re, json

root=Path(__file__).resolve().parents[1]
oldroot=Path('C:/Users/MrDarko/Desktop/DarkVS/DarkVS')
cache=Path('C:/Users/MrDarko/.gradle/caches')
work=root/'build/legacy-migration'
work.mkdir(parents=True,exist_ok=True)

def read_tiny(path):
    classes={}
    current=None
    for line in path.read_text(encoding='utf-8').splitlines()[1:]:
        columns=line.split('\t')
        if columns[0]=='c':
            current={'official':columns[1],'id':columns[2],'name':columns[3],'members':{}}
            classes[columns[2]]=current
        elif len(columns)>5 and columns[0]=='' and columns[1] in ['f','m']:
            current['members'][(columns[1],columns[4])]={'desc':columns[2],'official':columns[3],'name':columns[5]}
    return classes

old=read_tiny(cache/'fabric-loom/1.21.4/net.fabricmc.yarn.1_21_4.1.21.4+build.8-v2/mappings.tiny')
new=read_tiny(cache/'fabric-loom/1.21.11/loom.mappings.1_21_11.layered+hash.2198-v2/mappings.tiny')
officials={c['official']:c['name'] for c in old.values()}
def desc(value): return re.sub(r'L([^;]+);',lambda m:'L'+officials.get(m[1],m[1])+';',value)
lines=['tiny\t2\t0\told\tnew']
counts={'classes':0,'methods':0,'fields':0}
for key,c in old.items():
    target=new.get(key)
    if target is None: continue
    lines.append('c\t'+c['name']+'\t'+target['name']); counts['classes']+=1
    for (kind,name),member in c['members'].items():
        mapped=target['members'].get((kind,name))
        if mapped and member['name']!=mapped['name']:
            lines.append('\t'+kind+'\t'+desc(member['desc'])+'\t'+member['name']+'\t'+mapped['name'])
            counts['methods' if kind=='m' else 'fields']+=1
(work/'migration.tiny').write_text('\n'.join(lines)+'\n',encoding='utf-8')

libraries=[str(p) for p in (oldroot/'.gradle/loom-cache/minecraftMaven').rglob('*.jar') if 'sources' not in p.name]
libraries += [str(oldroot/'build/classes/java/main')]
libraries += [str(p) for p in (oldroot/'.gradle/loom-cache/remapped_mods').rglob('*.jar') if 'sources' not in p.name]
libraries += [str(p) for p in (cache/'modules-2/files-2.1').rglob('*.jar') if 'sources' not in p.name and 'minecraft' not in str(p)]
(work/'classpath.txt').write_text('\n'.join(libraries),encoding='utf-8')
runtime=[p for p in libraries if any(s in p.replace('\\','/') for s in [
    '/mercury/0.4.3/','/lorenz/0.5.7/','/bombe/','/mapping-io/0.8.0/','/lorenz-tiny/4.0.2/'])]
(work/'java.args').write_text('-Xmx2G\n-cp\n"'+(';'.join(runtime)+';'+str(work/'classes')).replace('\\','/')+'"\nMigrateLegacy\n"'+str(work).replace('\\','/')+'"\n"'+str(oldroot/'src/main/java').replace('\\','/')+'"\n',encoding='utf-8')
(work/'javac.args').write_text('-cp\n"'+(';'.join(runtime)).replace('\\','/')+'"\n-d\n"'+str(work/'classes').replace('\\','/')+'"\n"'+str(root/'tools/MigrateLegacy.java').replace('\\','/')+'"\n',encoding='utf-8')
modules=[]
for file in sorted((oldroot/'src/main/java/dev/darkvisuals/modules/impl').rglob('*.java')):
    content=file.read_text(encoding='utf-8')
    if re.search(r'extends\s+Module\b',content): modules.append({'name':file.stem,'category':file.parent.name,'source':str(file.relative_to(oldroot)),'status':'pending'})
(work/'modules.json').write_text(json.dumps(modules,ensure_ascii=False,indent=2),encoding='utf-8')
print(json.dumps({'mappings':counts,'modules':len(modules),'classpath':len(libraries)}))
