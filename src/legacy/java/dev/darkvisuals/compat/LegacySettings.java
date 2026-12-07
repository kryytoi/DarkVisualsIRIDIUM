package dev.darkvisuals.compat;

import com.example.darkiridium.client.feature.FeatureSetting;
import com.google.gson.JsonPrimitive;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.Setting;
import dev.darkvisuals.modules.settings.impl.*;
import java.lang.reflect.Field;
import java.util.*;

public final class LegacySettings {
    private LegacySettings() {}
    public static List<FeatureSetting> adapt(Module module) {
        var result=new ArrayList<FeatureSetting>(); var names=new HashSet<String>(); var visited=new IdentityHashMap<Setting<?>,FeatureSetting>();
        for(Class<?> type=module.getClass();type!=null && type!=Module.class;type=type.getSuperclass()) {
            for(Field field:type.getDeclaredFields()) if(Setting.class.isAssignableFrom(field.getType())) {
                try { field.setAccessible(true); append(result,names,visited,field.getName(),(Setting<?>)field.get(module)); }
                catch(ReflectiveOperationException failure) { throw new IllegalStateException("Cannot adapt "+field.getName(),failure); }
            }
        }
        for(var setting:module.getSettings()) append(result,names,visited,"setting"+result.size(),setting);
        return List.copyOf(result);
    }
    @SuppressWarnings({"rawtypes","unchecked"})
    private static void append(List<FeatureSetting> output,Set<String> names,Map<Setting<?>,FeatureSetting> visited,String id,Setting<?> original) {
        if(original==null || visited.containsKey(original)) return;
        visited.put(original,null);
        while(!names.add(id)) id+="_";
        String label=original.getName(); Object value=original.getValue(); FeatureSetting adapted;
        if(original instanceof ListSetting list) {
            int index=0;
            for(var child:list.getValue()) {
                append(output,names,visited,id+"."+(index++),child);
                var adaptedChild=visited.get(child);
                if(adaptedChild==null) continue;
                adaptedChild.visibleWhen(()->list.isVisible() && child.isVisible());
                if(list.isSingleSelect()) adaptedChild.bind(()->new JsonPrimitive(child.getValue()),v->{
                    if(v.getAsBoolean()) for(var sibling:list.getValue()) if(sibling!=child) sibling.setValue(false);
                    child.setValue(v.getAsBoolean());
                });
            }
            return;
        }
        if(original instanceof ButtonSetting button) {
            var action=FeatureSetting.action(id,label,button::click).visibleWhen(original::isVisible);
            visited.put(original,action); output.add(action); return;
        }
        if(original instanceof BindSetting bind) {
            var key=FeatureSetting.key(id,label,bind.getValue().getKey()).bind(
                    ()->new JsonPrimitive(bind.getValue().getKey()),v->bind.getValue().setKey(v.getAsInt()));
            key.visibleWhen(original::isVisible); visited.put(original,key); output.add(key);
            var device=FeatureSetting.choice(id+".device",label+" · Устройство",bind.getValue().isMouse()?"Mouse":"Keyboard",List.of("Keyboard","Mouse"))
                    .bind(()->new JsonPrimitive(bind.getValue().isMouse()?"Mouse":"Keyboard"),v->bind.getValue().setMouse(v.getAsString().equals("Mouse"))).visibleWhen(original::isVisible);
            var mode=FeatureSetting.choice(id+".mode",label+" · Режим",bind.getValue().getMode().name(),List.of("TOGGLE","HOLD"))
                    .bind(()->new JsonPrimitive(bind.getValue().getMode().name()),v->bind.getValue().setMode(dev.darkvisuals.modules.settings.api.Bind.Mode.valueOf(v.getAsString()))).visibleWhen(original::isVisible);
            output.add(device); output.add(mode); return;
        }
        if(original instanceof EnumSetting enumeration) {
            Object[] constants=value.getClass().getEnumConstants();
            List<String> choices=Arrays.stream(constants).map(v->((Enum<?>)v).name()).toList();
            adapted=FeatureSetting.choice(id,label,((Enum<?>)value).name(),choices)
                    .choiceLabels(name->{
                        for(Object constant:constants) {
                            if(((Enum<?>)constant).name().equals(name)) {
                                return constant instanceof dev.darkvisuals.modules.settings.api.Nameable named
                                        ?named.getName():name;
                            }
                        }
                        return name;
                    })
                    .bind(()->new JsonPrimitive(((Enum<?>)enumeration.getValue()).name()),
                            v->enumeration.setEnumValue(v.getAsString()));
        } else if(original instanceof NumberSetting number) {
            adapted=FeatureSetting.number(id,label,number.getValue(),number.getMin(),number.getMax(),Math.max(.0001,number.getIncrement())).bind(
                    ()->new JsonPrimitive(number.getValue()),v->number.setValue(v.getAsFloat()));
        } else if(original instanceof ColorSetting color) {
            adapted=FeatureSetting.color(id,label,color.getValue()).bind(()->new JsonPrimitive(color.getValue()),v->color.set(v.getAsInt()));
        } else if(value instanceof Boolean) {
            Setting raw=original; adapted=FeatureSetting.bool(id,label,(boolean)value).bind(()->new JsonPrimitive((Boolean)raw.getValue()),v->raw.setValue(v.getAsBoolean()));
        } else if(value instanceof String) {
            Setting raw=original; adapted=FeatureSetting.text(id,label,(String)value).bind(()->new JsonPrimitive((String)raw.getValue()),v->raw.setValue(v.getAsString()));
        } else return;
        adapted.visibleWhen(original::isVisible); visited.put(original,adapted); output.add(adapted);
    }
}
