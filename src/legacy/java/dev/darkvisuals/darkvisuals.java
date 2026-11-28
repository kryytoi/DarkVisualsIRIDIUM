package dev.darkvisuals;

import dev.darkvisuals.client.managers.ModuleManager;
import dev.darkvisuals.client.managers.AutoSaveManager;
import dev.darkvisuals.client.managers.NotifyManager;
import meteordevelopment.orbit.EventBus;
import meteordevelopment.orbit.IEventBus;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.resources.Identifier;
import java.io.File;
import java.lang.invoke.MethodHandles;

public final class darkvisuals {
    private static final darkvisuals INSTANCE=new darkvisuals();
    public static final org.slf4j.Logger LOGGER=com.example.darkiridium.Darkiridium.LOGGER;
    private final IEventBus events=new EventBus();
    private final ModuleManager modules=new ModuleManager();
    private final NotifyManager notifications=new NotifyManager();
    private final AutoSaveManager autoSave=new AutoSaveManager();
    private final long initTime=System.currentTimeMillis();
    private darkvisuals() {
        events.registerLambdaFactory("dev.darkvisuals",(lookup,klass)->(MethodHandles.Lookup)lookup.invoke(null,klass,MethodHandles.lookup()));
    }
    public static darkvisuals getInstance() { return INSTANCE; }
    public IEventBus getEventHandler() { return events; }
    public ModuleManager getModuleManager() { return modules; }
    public NotifyManager getNotifyManager() { return notifications; }
    public AutoSaveManager getAutoSaveManager() { return autoSave; }
    public long getInitTime() { return initTime; }
    public File getGlobalsDir() { return FabricLoader.getInstance().getConfigDir().resolve("darkiridium/legacy").toFile(); }
    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath("darkvisuals",path); }
    public static void post(Object event) { INSTANCE.events.post(event); }
}
