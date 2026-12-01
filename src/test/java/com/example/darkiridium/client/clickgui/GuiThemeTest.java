package com.example.darkiridium.client.clickgui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class GuiThemeTest {
    @Test
    void roundTripsHsbAndHexColors() {
        for (int color : new int[]{0xFFB397F5, 0xFF83D9F5, 0xFFD97757, 0xFF121019, 0xFFFFFFFF, 0xFF000000}) {
            float[] hsb = GuiTheme.rgbToHsb(color);
            int converted = GuiTheme.hsbToRgb(hsb[0], hsb[1], hsb[2]);
            assertEquals(color, converted, "Mismatch for " + GuiTheme.toHex(color));
        }
        assertEquals("#B397F5", GuiTheme.toHex(0xFFB397F5));
    }
}
