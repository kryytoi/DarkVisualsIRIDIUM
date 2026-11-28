from pathlib import Path
import json

root=Path(__file__).resolve().parents[1]
modules=json.loads((root/'build/legacy-migration/modules.json').read_text(encoding='utf-8'))
names=[]
for module in modules:
    if module['name']=='HUD': continue
    source=module['source'].replace('\\','/')
    names.append(source.split('src/main/java/')[1].replace('/','.').removesuffix('.java'))
code='''package dev.darkvisuals.compat;

import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.modules.api.Module;

/** Generated from every module in the 1.21.4 source tree; helpers are not toggles. */
public final class LegacyRegistry {
    private LegacyRegistry() {}
    public static final java.util.List<String> CLASSES=java.util.List.of(
'''
code+=',\n'.join('            "'+name+'"' for name in names)
code+='''
    );
    public static void register() {
        for(String name:CLASSES) {
            try {
                Module module=(Module)Class.forName(name).getDeclaredConstructor().newInstance();
                darkvisuals.getInstance().getModuleManager().register(module);
            } catch(ReflectiveOperationException failure) {
                throw new IllegalStateException("Cannot initialize migrated module "+name,failure);
            }
        }
        net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.END_CLIENT_TICK.register(client-> {
            dev.darkvisuals.client.managers.ThemeManager.getInstance().tick();
            darkvisuals.post(new dev.darkvisuals.client.events.impl.EventTick());
        });
    }
}
'''
(root/'src/legacy/java/dev/darkvisuals/compat/LegacyRegistry.java').write_text(code,encoding='utf-8')
print('Generated registrations:',len(names),'plus native HUD')
