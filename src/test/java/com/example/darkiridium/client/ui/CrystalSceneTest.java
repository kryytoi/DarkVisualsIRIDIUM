package com.example.darkiridium.client.ui;

import org.junit.jupiter.api.Test;
import org.joml.Matrix3x2f;
import static org.junit.jupiter.api.Assertions.*;

class CrystalSceneTest {
    @Test
    void preservesTheSceneClipAtDesktopCompactAndMinimumSizes() {
        for (int[] screen : new int[][]{{640, 360, 296}, {426, 240, 208}, {320, 180, 168}}) {
            var bounds = CrystalScene.bounds(screen[0], screen[1], screen[2]);
            assertEquals(screen[2], bounds.x());
            assertEquals(screen[0], bounds.x() + bounds.width());
            assertEquals(screen[1], bounds.height());
            assertTrue(bounds.centerX() > bounds.x() && bounds.centerX() < screen[0]);
            assertTrue(bounds.centerY() - bounds.size() * 1.6f >= 0);
            assertTrue(bounds.centerY() + bounds.size() * 1.6f <= screen[1]);
            assertEquals(0, bounds.y());
        }
        assertEquals(0, CrystalScene.bounds(320, 180, 1000).width());
    }

    @Test
    void allPalettesStayWithinTheMeshBudgetAtCursorAndAnimationExtremes() {
        for (CrystalPalette palette : CrystalPalette.values()) {
            for (int[] screen : new int[][]{{640, 360, 296}, {426, 240, 208}, {320, 180, 168}}) {
                var bounds = CrystalScene.bounds(screen[0], screen[1], screen[2]);
                for (float x : new float[]{-100, 0, 100}) {
                    for (float y : new float[]{-100, 0, 100}) {
                        GuiMesh mesh = CrystalScene.buildMesh(bounds, x, y, palette, new Matrix3x2f());
                        assertTrue(mesh.hasFiniteVertices(), palette + " at " + x + ", " + y);
                        assertTrue(mesh.primitiveCount() > 0);
                        assertTrue(mesh.primitiveCount() <= CrystalScene.MAX_PRIMITIVES,
                                "Scene budget exceeded: " + mesh.primitiveCount());
                        assertEquals(bounds.x(), mesh.scissorArea().left());
                        assertEquals(screen[0], mesh.scissorArea().right());
                    }
                }
            }
        }
    }

    @Test
    void idleDriftAndClickImpulseStayWithinMeshBudget() {
        var bounds = CrystalScene.bounds(640, 360, 296);
        for (float phase : new float[]{0f, 1.25f, 4.7f, 12.3f}) {
            for (float impulse : new float[]{0f, 0.35f, 1f}) {
                GuiMesh mesh = CrystalScene.buildMesh(bounds, 0.2f, -0.1f, phase, impulse,
                        CrystalPalette.AMETHYST, new Matrix3x2f());
                assertTrue(mesh.hasFiniteVertices());
                assertTrue(mesh.primitiveCount() > 0 && mesh.primitiveCount() <= CrystalScene.MAX_PRIMITIVES);
            }
        }
    }
}
