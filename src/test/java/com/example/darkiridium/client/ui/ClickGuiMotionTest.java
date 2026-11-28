package com.example.darkiridium.client.ui;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class ClickGuiMotionTest {
    @Test void startsAtTheFirstFrameAndFinishesOnlyAfterTheClosingAnimation() {
        var motion=new ClickGuiMotion(); long first=10_000_000_000L;
        assertEquals(0,motion.value(first));
        assertEquals(1,motion.value(first+300_000_000L));
        motion.close(first+400_000_000L);
        assertEquals(1,motion.value(first+400_000_000L));
        assertFalse(motion.finished(first+500_000_000L));
        assertTrue(motion.value(first+500_000_000L)>0);
        assertTrue(motion.finished(first+700_000_000L)); assertEquals(0,motion.value(first+700_000_000L));
    }
    @Test void anEarlyCloseDoesNotJumpToFullOpacityAndSectionsSwapWhileInvisible() {
        var motion=new ClickGuiMotion(); motion.value(0); float before=motion.value(80_000_000L);
        motion.close(80_000_000L); assertEquals(before,motion.value(80_000_000L));
        assertEquals(1,ClickGuiMotion.contentOpacity(0)); assertEquals(0,ClickGuiMotion.contentOpacity(.5f));
        assertEquals(1,ClickGuiMotion.contentOpacity(1));
    }
}
