package dev.darkvisuals.modules.api;

import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.util.Wrapper;
import dev.darkvisuals.modules.settings.Setting;
import dev.darkvisuals.modules.settings.api.Bind;
import com.example.darkiridium.client.feature.ClientFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import java.util.*;

public abstract class Module implements Wrapper {
    private final String name,description;
    private final dev.darkvisuals.modules.api.Category category;
    protected boolean toggled;
    private Bind bind=new Bind(-1,false);
    private final List<Setting<?>> settings=new ArrayList<>();
    private List<FeatureSetting> adapted;
    public Module(String name,dev.darkvisuals.modules.api.Category category,String description) {
        this.name=name; this.category=category; this.description=description;
    }
    public Module(String name,dev.darkvisuals.modules.api.Category category) { this(name,category,name); }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public dev.darkvisuals.modules.api.Category getCategory() { return category; }
    public List<Setting<?>> getSettings() { return settings; }
    public Bind getBind() { return bind; }
    public void setBind(Bind bind) { this.bind=bind; }
    public boolean isToggled() { return toggled; }
    public void onEnable() { toggled=true; darkvisuals.getInstance().getEventHandler().subscribe(this); }
    public void onDisable() { toggled=false; darkvisuals.getInstance().getEventHandler().unsubscribe(this); }
    public void setToggled(boolean value) { setEnabled(value); }
    public void toggle() { setEnabled(!toggled); }
    public String id() { return "legacy-"+getClass().getSimpleName().toLowerCase(Locale.ROOT); }
    public ClientFeature.Category category() {
        return category==dev.darkvisuals.modules.api.Category.Utility?ClientFeature.Category.UTILITY:ClientFeature.Category.VISUALS;
    }
    public String nameKey() { return name; }
    public String descriptionKey() { return description; }
    public boolean isEnabled() { return toggled; }
    public void setEnabled(boolean value) { if(value==toggled) return; if(value) onEnable(); else onDisable(); }
    public int defaultBind() { return bind.isMouse()?-1:bind.getKey(); }
    public List<FeatureSetting> settings() {
        if(adapted==null) adapted=dev.darkvisuals.compat.LegacySettings.adapt(this);
        return adapted;
    }
    public static boolean fullNullCheck() { return mc.player==null || mc.level==null; }
}
