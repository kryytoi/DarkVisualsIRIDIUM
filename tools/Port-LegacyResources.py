from pathlib import Path
import shutil,re

root=Path(__file__).resolve().parents[1]
old=Path('C:/Users/MrDarko/Desktop/DarkVS/DarkVS/src/main/resources/assets/darkvisuals')
target=root/'src/main/resources/assets/darkvisuals'
for file in old.rglob('*'):
    if not file.is_file(): continue
    destination=target/file.relative_to(old)
    destination.parent.mkdir(parents=True,exist_ok=True)
    if destination.exists(): continue
    if file.suffix in ['.vsh','.fsh','.glsl']:
        text=file.read_text(encoding='utf-8')
        text=re.sub(r'uniform\s+(mat[234]|vec[234]|ivec[234]|float|int)\s+([A-Za-z_][A-Za-z0-9_]*)\s*;',
                    lambda m:'layout(std140) uniform '+m[2]+'Data { '+m[1]+' '+m[2]+'; };',text)
        destination.write_text(text,encoding='utf-8')
    else: shutil.copy2(file,destination)
print(f'Copied legacy assets with UBO shader declarations: {len(list(target.rglob("*")))} entries')
