package dev.darkvisuals.modules.settings;

import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.EventSettingChange;
import java.util.function.Supplier;

public abstract class Setting<Value> {
    private final String name;
    protected Value value, defaultValue;
    private Supplier<Boolean> visible=()->true;
    public Setting(String name,Value value) { this.name=name; this.value=value; this.defaultValue=value; }
    public Setting(String name,Value value,Supplier<Boolean> visible) { this(name,value); this.visible=visible; }
    public String getName() { return name; }
    public Value getValue() { return value; }
    public Value getDefaultValue() { return defaultValue; }
    public void setDefaultValue(Value value) { defaultValue=value; }
    public Supplier<Boolean> getVisible() { return visible; }
    public void setVisible(Supplier<Boolean> visible) { this.visible=visible; }
    public boolean isVisible() { return visible.get(); }
    public void setValue(Value value) {
        var event=new EventSettingChange(this); darkvisuals.post(event);
        if(!event.isCancelled()) this.value=value;
    }
    public void reset() { setValue(defaultValue); }
}
