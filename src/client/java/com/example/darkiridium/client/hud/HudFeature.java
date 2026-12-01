package com.example.darkiridium.client.hud;

import com.example.darkiridium.client.feature.BaseFeature;
import com.example.darkiridium.client.feature.FeatureSetting;
import net.minecraft.client.Minecraft;
import java.util.EnumMap;
import java.util.Map;

public final class HudFeature extends BaseFeature {
    public enum Element {
        WATERMARK("watermark", 0, 0), POTIONS("potions", 1, 0), NEAR("near", 1, .22),
        KEYBINDS("keybinds", 0, .22), COOLDOWNS("cooldowns", 0, .47),
        NOTIFICATIONS("notifications", 1, .60), TARGET("target", .5, .76),
        ARMOR("armor", .5, .94), MUSIC("music", 0, .94), INVENTORY("inventory", 1, .94),
        PEARL_CAM("pearl_cam", .5, .13), RADAR("radar", 0, .68);
        public final String id;
        final double x, y;
        Element(String id, double x, double y) { this.id=id; this.x=x; this.y=y; }
        public String label() { return "darkiridium.hud."+id; }
    }
    private final Map<Element, FeatureSetting> visible=new EnumMap<>(Element.class);
    private final Map<Element, FeatureSetting> xs=new EnumMap<>(Element.class), ys=new EnumMap<>(Element.class);
    public final FeatureSetting scale, opacity;
    public HudFeature() {
        super("hud", Category.VISUALS, true);
        for (var element:Element.values()) {
            visible.put(element, setting(FeatureSetting.bool(element.id,element.label(),true)));
            xs.put(element, setting(FeatureSetting.number(element.id+".x",element.label(),element.x,0,1,.01).hidden()));
            ys.put(element, setting(FeatureSetting.number(element.id+".y",element.label(),element.y,0,1,.01).hidden()));
        }
        scale=setting(FeatureSetting.number("scale","darkiridium.hud.scale",1,.6,1.6,.1));
        opacity=setting(FeatureSetting.number("opacity","darkiridium.hud.opacity",.87,.15,1,.05));
        setting(FeatureSetting.action("editor","darkiridium.hud.editor",()-> {
            Minecraft mc=Minecraft.getInstance();
            if(mc.player!=null) mc.setScreen(new HudEditorScreen(mc.screen));
        }));
        setting(FeatureSetting.action("reset","darkiridium.hud.reset",()-> {
            xs.values().forEach(FeatureSetting::reset); ys.values().forEach(FeatureSetting::reset);
        }));
    }
    public boolean visible(Element element) { return visible.get(element).bool(); }
    public double x(Element element) { return xs.get(element).number(); }
    public double y(Element element) { return ys.get(element).number(); }
    public void position(Element element,double x,double y) {
        xs.get(element).set(new com.google.gson.JsonPrimitive(x));
        ys.get(element).set(new com.google.gson.JsonPrimitive(y));
    }
}
