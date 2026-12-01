package com.example.darkiridium.client.ui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MainMenuStyleTest {
    @Test
    void keepsActionsInsideLeftHalfWhenSceneIsVisible() {
        for (int[] size : new int[][]{{640, 360}, {426, 240}, {320, 180}}) {
            var layout = MainMenuStyle.layout(size[0], size[1], 8, 4, 7);
            assertTrue(layout.showScene());
            assertTrue(layout.left() + layout.width() <= size[0] / 2);
            assertTrue(layout.actionY(7) + layout.row() < layout.footer());
            assertTrue(layout.dividerY(4) > layout.actionY(3) + layout.row());
            assertTrue(layout.dividerY(4) < layout.actionY(4));
            assertTrue(layout.dividerY(7) > layout.actionY(6) + layout.row());
            assertTrue(layout.dividerY(7) < layout.actionY(7));
        }
    }

    @Test
    void centersActionsWhenWindowIsTooNarrowForCrystalScene() {
        var layout = MainMenuStyle.layout(160, 320, 7, 3, 6);
        assertFalse(layout.showScene());
        assertEquals((160 - layout.width()) / 2, layout.left());
        assertTrue(layout.actionY(6) + layout.row() < layout.footer());
    }
}
