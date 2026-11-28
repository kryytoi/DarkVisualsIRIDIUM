from pathlib import Path
import re,json

root=Path(__file__).resolve().parents[1]
source=root/'build/legacy-migration/sources'
destination=root/'src/legacy/java'
files={str(p.relative_to(source).with_suffix('')).replace('\\','/').replace('/','.'):p for p in source.rglob('*.java')}
blocked={'dev.darkvisuals.darkvisuals','dev.darkvisuals.modules.api.Module','dev.darkvisuals.modules.settings.Setting',
         'dev.darkvisuals.client.managers.ModuleManager','dev.darkvisuals.client.managers.AutoSaveManager',
         'dev.darkvisuals.client.managers.ThemeManager','dev.darkvisuals.modules.impl.render.HUD','dev.darkvisuals.modules.impl.render.UI'}
skip_prefixes=('dev.darkvisuals.security.','dev.darkvisuals.liteapi.','dev.darkvisuals.client.ui.mainmenu.',
               'dev.darkvisuals.client.ui.hud.','dev.darkvisuals.client.ui.clickgui.')
pending=[key for key in files if key.startswith('dev.darkvisuals.modules.impl.')]
selected=set()
while pending:
    key=pending.pop()
    if key in selected or key in blocked or key.startswith(skip_prefixes): continue
    selected.add(key)
    content=files[key].read_text(encoding='utf-8')
    for name in re.findall(r'dev\.darkvisuals(?:\.[A-Za-z_$][A-Za-z0-9_$]*)+(?:\.\*)?',content):
        if name.endswith('.*'):
            prefix=name[:-1]
            pending.extend(n for n in files if n.startswith(prefix) and '.' not in n[len(prefix):])
        else:
            while name not in files and name.startswith('dev.darkvisuals.'):
                name=name.rpartition('.')[0]
            if name in files: pending.append(name)
    package=key.rpartition('.')[0]
    for candidate in files:
        if candidate.rpartition('.')[0]==package and re.search(r'\b'+re.escape(candidate.rpartition('.')[2])+r'\b',content):
            pending.append(candidate)

for name in sorted(selected):
    path=files[name]
    target=destination/path.relative_to(source)
    target.parent.mkdir(parents=True,exist_ok=True)
    if not target.exists(): target.write_text(path.read_text(encoding='utf-8'),encoding='utf-8')
(root/'build/legacy-migration/staged.json').write_text(json.dumps(sorted(selected),indent=2),encoding='utf-8')
print(f'Staged {len(selected)} source files, including {sum(n.startswith("dev.darkvisuals.modules.impl.") for n in selected)} module/helper files')
