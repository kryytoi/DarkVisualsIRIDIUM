package com.example.darkiridium.client.hud;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class HudMathTest {
    @Test void radiusIncludesBoundaryAndRejectsInvalidDistances() {
        assertTrue(HudMath.nearby(2500)); assertFalse(HudMath.nearby(2500.001));
        assertFalse(HudMath.nearby(Double.NaN)); assertFalse(HudMath.nearby(-1));
    }
    @Test void arrowFollowsPlayerHeading() {
        assertEquals(0,HudMath.bearing(0,10,0),1e-7);
        assertEquals(-Math.PI/2,HudMath.bearing(10,0,0),1e-7);
        assertEquals(Math.PI/2,HudMath.bearing(-10,0,0),1e-7);
        assertEquals(0,HudMath.bearing(-10,0,90),1e-7);
    }
    @Test void durabilityClampsAndHandlesUnbreakableItems() {
        assertEquals(75,HudMath.durability(100,25)); assertEquals(0,HudMath.durability(100,200));
        assertEquals(100,HudMath.durability(0,0));
    }
    @Test void effectTimersHandleMinutesAndUnknownTime() {
        assertEquals("2:03",HudMath.time(123)); assertEquals("0:00",HudMath.time(0)); assertEquals("—",HudMath.time(-1));
    }
    @Test void positionsRemainInViewportAfterDragging() {
        assertEquals(1,HudMath.normalized(1000,640,200)); assertEquals(0,HudMath.normalized(-2,640,200));
        assertEquals(.5,HudMath.normalized(220,640,200));
    }
    @Test void radarProjectsAndClampsRelativeTargets() {
        var ahead = HudMath.radarPoint(0, 28, 0, 56, 40);
        assertFalse(ahead.clamped());
        assertEquals(0, ahead.x(), 1e-4);
        assertEquals(-20, ahead.y(), 1e-4);

        var far = HudMath.radarPoint(-200, 0, 0, 56, 40);
        assertTrue(far.clamped());
        assertEquals(40, Math.hypot(far.x(), far.y()), 1e-4);
    }
}
