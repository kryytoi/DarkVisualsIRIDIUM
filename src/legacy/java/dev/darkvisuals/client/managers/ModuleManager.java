package dev.darkvisuals.client.managers;

import dev.darkvisuals.modules.api.Module;
import com.example.darkiridium.client.clickgui.ClickGuiManager;
import java.util.*;

public final class ModuleManager {
    private final List<Module> modules=new ArrayList<>();
    public List<Module> getModules() { return List.copyOf(modules); }
    public Module getModuleByName(String name) { return modules.stream().filter(m->m.getName().equalsIgnoreCase(name) || m.getClass().getSimpleName().equalsIgnoreCase(name)).findFirst().orElse(null); }
    public <T extends Module> T getModule(Class<T> type) { return modules.stream().filter(type::isInstance).map(type::cast).findFirst().orElse(null); }
    public <T extends Module> T getModuleByClass(Class<T> type) { return getModule(type); }
    public void register(Module module) { modules.add(module); ClickGuiManager.get().register(new dev.darkvisuals.compat.LegacyFeature(module)); }
}
