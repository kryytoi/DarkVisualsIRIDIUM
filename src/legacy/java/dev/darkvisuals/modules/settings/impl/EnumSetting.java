package dev.darkvisuals.modules.settings.impl;

import dev.darkvisuals.modules.settings.Setting;
import dev.darkvisuals.modules.settings.api.EnumConverter;
import dev.darkvisuals.modules.settings.api.Nameable;

import java.util.function.Supplier;

public class EnumSetting<Value extends Enum<?>> extends Setting<Value> {

    public EnumSetting(String name, Value defaultValue) {
        super(name, defaultValue);
    }

    public EnumSetting(String name, Value defaultValue, Supplier<Boolean> visible) {
        super(name, defaultValue, visible);
    }

    public void increaseEnum() {
        setValue((Value) EnumConverter.increaseEnum(value));
    }

    public String currentEnumName() {
        return value instanceof Nameable named?named.getName():value.name();
    }

    public void setEnumValue(String value) {
        for (Value e : (Value[]) this.value.getClass().getEnumConstants()) {

            if (e.name().equalsIgnoreCase(value) || (e instanceof Nameable named && named.getName().equalsIgnoreCase(value))) {
                setValue(e);
                return;
            }
        }
        throw new IllegalArgumentException("Unknown enum choice: "+value);
    }
}
