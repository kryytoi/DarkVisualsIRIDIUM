package dev.darkvisuals.modules.impl.render;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class KillMotionTest {
    @Test void allAnimationPhasesStayFiniteAndDisappearAtBothEnds() {
        for(int frame=0;frame<=1000;frame++) {
            double t=frame/1000d;
            double opacity=KillMotion.envelope(t,.14,.7);
            assertTrue(Double.isFinite(opacity)&&opacity>=0&&opacity<=1);
            assertTrue(Double.isFinite(KillMotion.phase(t,.57,1)));
        }
        assertEquals(0,KillMotion.envelope(0,.14,.7));
        assertEquals(0,KillMotion.envelope(1,.14,.7));
        assertEquals(1,KillMotion.envelope(.5,.14,.7));
        assertEquals(0,KillMotion.phase(-1,0,1));
        assertEquals(1,KillMotion.phase(2,0,1));
    }

    @Test void sweptBoxesStopAtFloorsWallsAndCeilings() {
        AABB part=new AABB(-.2,1,-.2,.2,1.5,.2);
        assertEquals(-1,KillMotion.clip(part,new AABB(-5,-1,-5,5,0,5),-3,1),1e-9);
        assertEquals(.8,KillMotion.clip(part,new AABB(1,0,-1,2,3,1),3,0),1e-9);
        assertEquals(.5,KillMotion.clip(part,new AABB(-1,2,-1,1,3,1),2,1),1e-9);
        assertEquals(-.8,KillMotion.clip(part,new AABB(-2,0,-1,-1,3,1),-3,0),1e-9);
        assertEquals(-3,KillMotion.clip(part,new AABB(5,-1,5,6,0,6),-3,1),1e-9);
    }

    @Test void restingContactDoesNotPermitSinkingOrMovingIntoAWall() {
        AABB part=new AABB(0,0,0,1,1,1);
        assertEquals(0,KillMotion.clip(part,new AABB(0,-1,0,1,0,1),-.01,1));
        assertEquals(0,KillMotion.clip(part,new AABB(1,0,0,2,1,1),.01,0));
        assertEquals(.1,KillMotion.clip(part,new AABB(0,-1,0,1,0,1),.1,1));
    }

    @Test void gravityDependsOnSimulationTimeNotRenderedFrames() {
        Vec3 one=KillMotion.gravity(Vec3.ZERO,1);
        Vec3 ticks=Vec3.ZERO;
        for(int i=0;i<20;i++) ticks=KillMotion.gravity(ticks,KillMotion.STEP);
        assertEquals(one.y,ticks.y,1e-9);
        assertEquals(0,ticks.x); assertEquals(0,ticks.z);
        assertTrue(KillMotion.MAX_EFFECTS<=16);
    }
}
