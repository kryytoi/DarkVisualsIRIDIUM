package com.example.darkiridium.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClickGuiLayoutTest {
    @Test void allSevenTabsAndRowsFitAtCommonGuiScales() {
        for (int[] screen : new int[][]{{320, 180}, {426, 240}, {480, 280}, {640, 360}, {1920, 1080}}) {
            var layout = ClickGuiLayout.calculate(screen[0], screen[1]);
            assertEquals(screen[0], layout.width()); assertEquals(screen[1], layout.height());
            var group = layout.navigation();
            for (int tab = 0; tab < 7; tab++) {
                var rect = layout.tab(tab);
                assertTrue(rect.x() >= group.x() && rect.y() >= group.y());
                assertTrue(rect.right() <= group.right() && rect.bottom() <= group.bottom());
                if (tab > 0) {
                    var previous = layout.tab(tab - 1);
                    assertTrue(previous.right() <= rect.x());
                }
            }
            assertTrue(group.right() < layout.create().x());
            assertTrue(layout.create().right() < layout.close().x());
            assertTrue(layout.create().right()<layout.settings().x());
            assertTrue(layout.settings().right()<layout.close().x());
            assertTrue(layout.panel().x()>0 && layout.panel().y()>0);
            assertTrue(layout.panel().right()<screen[0] && layout.panel().bottom()<screen[1]);
            assertTrue(layout.close().right() <= layout.width());
            assertTrue(layout.search().bottom() < layout.contentY());
            assertTrue(layout.contentWidth() > 0 && layout.contentHeight() >= layout.rowHeight());
            assertTrue(layout.rows() > 0);
            assertTrue((layout.rows()-1)*layout.rowPitch()+layout.rowHeight() <= layout.contentHeight());
        }
    }
    @Test void keepsTheReferenceProportionsInsideACenteredWindow() {
        var layout = ClickGuiLayout.calculate(600,320);
        assertEquals(480,layout.panel().width(),.001);
        assertEquals(256,layout.panel().height(),.001);
        assertEquals(300,layout.panel().x()+layout.panel().width()/2,.001);
        assertEquals(160,layout.panel().y()+layout.panel().height()/2,.001);
        assertEquals(600f/320,layout.panel().width()/layout.panel().height(),.001);
        assertEquals(layout.panel().x()+layout.p(50),layout.search().x(),.001);
        assertEquals(layout.panel().right()-layout.p(50),layout.search().right(),.001);
    }
}
