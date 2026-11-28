package dev.darkvisuals.client.ui.hud;

import com.example.darkiridium.client.clickgui.ClickGuiManager;
import com.example.darkiridium.client.clickgui.GuiStyle;

public final class HudStyle {
    private HudStyle() {}
    public static boolean isLiquidGlass() { return ClickGuiManager.get().style()==GuiStyle.LIQUID_GLASS; }
    public static boolean isGlowing() { return false; }
    public static boolean isMinimalistic() { return !isLiquidGlass(); }
}
