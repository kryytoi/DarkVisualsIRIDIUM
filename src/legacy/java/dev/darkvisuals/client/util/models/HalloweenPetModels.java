package dev.darkvisuals.client.util.models;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import static dev.darkvisuals.client.util.renderer.LowPolyMesh.*;

import com.mojang.blaze3d.vertex.BufferBuilder;

/** Pet-local models; their chest, face and eyes all look along the owner's +Z direction. */
final class HalloweenPetModels {
    private static final int SKIN = 0xFF8BA766;
    private static final int SKIN_DARK = 0xFF536D3D;
    private static final int SHIRT = 0xFF3C7E8E;
    private static final int TROUSERS = 0xFF4C426B;
    private static final int GOLD = 0xFFE0AA54;
    private static final int BONE = 0xFFE8E2D0;
    private static final int DARK = 0xFF241C30;
    private static final int WOOD = 0xFF62412E;

    private HalloweenPetModels() {}

    static void zombie(BufferBuilder buffer, Matrix4f matrix, float phase) {
        float bend = (float) Math.cos(phase) * 0.015f;
        for (int side : new int[]{-1, 1}) {
            box(buffer, matrix, side * 0.075f, 0.17f, bend, 0.11f, 0.29f, 0.14f, TROUSERS);
            box(buffer, matrix, side * 0.075f, 0.055f, 0.04f, 0.12f, 0.075f, 0.20f, 0xFF332A40);
            box(buffer, matrix, side * 0.075f, 0.24f, 0.083f, 0.095f, 0.06f, 0.015f, 0xFF65567C);
        }
        box(buffer, matrix, 0, 0.50f, 0, 0.30f, 0.34f, 0.20f, SHIRT);
        box(buffer, matrix, 0, 0.34f, 0, 0.30f, 0.045f, 0.21f, 0xFF6B5034);
        box(buffer, matrix, 0, 0.50f, 0.108f, 0.026f, 0.24f, 0.018f, 0xFF77B5B7);
        box(buffer, matrix, -0.095f, 0.55f, 0.11f, 0.065f, 0.06f, 0.02f, GOLD);
        box(buffer, matrix, 0, 0.765f, 0, 0.275f, 0.25f, 0.26f, SKIN);
        box(buffer, matrix, -0.09f, 0.875f, -0.02f, 0.11f, 0.04f, 0.24f, SKIN_DARK);
        for (int side : new int[]{-1, 1}) {
            box(buffer, matrix, side * 0.066f, 0.79f, 0.138f, 0.060f, 0.050f, 0.018f, 0xFF263324);
            box(buffer, matrix, side * 0.066f, 0.79f, 0.151f, 0.022f, 0.028f, 0.012f, 0xFFE4CA6E);
            beam(buffer, matrix, side * 0.18f, 0.63f, 0,
                    side * 0.245f, 0.53f, 0.015f, 0.078f, SHIRT);
            beam(buffer, matrix, side * 0.245f, 0.53f, 0.015f,
                    side * PetPoses.HAND_X, PetPoses.HAND_Y, PetPoses.HAND_Z, 0.064f, SKIN);
            box(buffer, matrix, side * PetPoses.HAND_X, PetPoses.HAND_Y, PetPoses.HAND_Z,
                    0.076f, 0.067f, 0.067f, SKIN_DARK);
            beam(buffer, matrix, side * PetPoses.HAND_X, PetPoses.HAND_Y, PetPoses.HAND_Z - 0.075f,
                    side * PetPoses.HAND_X, PetPoses.HAND_Y, PetPoses.HAND_Z + 0.075f, 0.035f, WOOD);
        }
        box(buffer, matrix, 0, 0.73f, 0.148f, 0.032f, 0.06f, 0.03f, SKIN_DARK);
        box(buffer, matrix, 0, 0.681f, 0.14f, 0.11f, 0.023f, 0.018f, 0xFF3C4B2B);
        drawCord(buffer, matrix, phase);
    }

    private static void drawCord(BufferBuilder buffer, Matrix4f matrix, float phase) {
        int segments = 64, sides = 6;
        Vector3f[][] rings = new Vector3f[segments + 1][sides];
        for (int i = 0; i <= segments; i++) {
            PetPoses.Point point = PetPoses.ropePoint(i / (float) segments, phase);
            PetPoses.Point before = PetPoses.ropePoint(Math.max(0, i - 1) / (float) segments, phase);
            PetPoses.Point after = PetPoses.ropePoint(Math.min(segments, i + 1) / (float) segments, phase);
            Vector3f tangent = new Vector3f(after.x() - before.x(), after.y() - before.y(), after.z() - before.z()).normalize();
            Vector3f reference = Math.abs(tangent.y) < 0.9f ? new Vector3f(0, 1, 0) : new Vector3f(1, 0, 0);
            Vector3f normal = new Vector3f(tangent).cross(reference).normalize();
            Vector3f binormal = new Vector3f(tangent).cross(normal).normalize();
            for (int side = 0; side < sides; side++) {
                float angle = (float) (side * Math.PI * 2 / sides);
                rings[i][side] = new Vector3f(point.x(), point.y(), point.z())
                        .fma((float) Math.cos(angle) * 0.008f, normal)
                        .fma((float) Math.sin(angle) * 0.008f, binormal);
            }
        }
        for (int i = 0; i < segments; i++) {
            for (int side = 0; side < sides; side++) {
                int next = (side + 1) % sides;
                Vector3f a = rings[i][side], b = rings[i][next];
                Vector3f c = rings[i + 1][next], d = rings[i + 1][side];
                quad(buffer, matrix, a.x, a.y, a.z, b.x, b.y, b.z,
                        c.x, c.y, c.z, d.x, d.y, d.z, shade(0xFFE0C79A, 0.80f + side * 0.045f));
            }
        }
    }

    static void reaper(BufferBuilder buffer, Matrix4f matrix, float time) {
        box(buffer, matrix, 0, 0, 0, 0.31f, 0.44f, 0.25f, DARK);
        box(buffer, matrix, 0, -0.23f, 0, 0.41f, 0.09f, 0.29f, 0xFF3F304A);
        for (int fold = -1; fold <= 1; fold++) {
            box(buffer, matrix, fold * 0.105f, -0.025f, 0.139f, 0.032f, 0.34f, 0.018f, 0xFF59445F);
        }
        box(buffer, matrix, 0, 0.22f, 0, 0.39f, 0.095f, 0.30f, 0xFF4B3657);
        box(buffer, matrix, 0, 0.235f, 0.164f, 0.11f, 0.055f, 0.027f, GOLD);
        box(buffer, matrix, 0, 0.14f, 0.143f, 0.025f, 0.12f, 0.021f, GOLD);
        // A hollow hood: the skull and facial features remain visible from the front.
        box(buffer, matrix, 0, 0.565f, 0, 0.34f, 0.075f, 0.29f, DARK);
        box(buffer, matrix, -0.145f, 0.435f, -0.015f, 0.06f, 0.25f, 0.25f, DARK);
        box(buffer, matrix, 0.145f, 0.435f, -0.015f, 0.06f, 0.25f, 0.25f, DARK);
        box(buffer, matrix, 0, 0.435f, -0.115f, 0.27f, 0.25f, 0.07f, DARK);
        box(buffer, matrix, 0, 0.445f, 0.060f, 0.22f, 0.20f, 0.21f, BONE);
        for (int side : new int[]{-1, 1}) {
            box(buffer, matrix, side * 0.057f, 0.47f, 0.174f, 0.049f, 0.058f, 0.018f, 0xFF241F29);
            box(buffer, matrix, side * 0.057f, 0.466f, 0.187f, 0.018f, 0.018f, 0.013f, GOLD);
        }
        box(buffer, matrix, 0, 0.42f, 0.18f, 0.025f, 0.029f, 0.018f, 0xFF5E5659);
        box(buffer, matrix, 0, 0.365f, 0.172f, 0.13f, 0.035f, 0.018f, 0xFF8A8176);
        for (int tooth = -1; tooth <= 1; tooth++) box(buffer, matrix, tooth * 0.04f, 0.366f, 0.186f, 0.018f, 0.03f, 0.013f, BONE);
        beam(buffer, matrix, -0.18f, 0.19f, 0, -0.30f, 0.23f, 0.12f, 0.085f, DARK);
        beam(buffer, matrix, 0.18f, 0.19f, 0, 0.29f, 0.10f, 0.10f, 0.085f, DARK);
        box(buffer, matrix, -0.30f, 0.23f, 0.12f, 0.062f, 0.075f, 0.062f, BONE);
        box(buffer, matrix, 0.29f, 0.10f, 0.10f, 0.062f, 0.075f, 0.062f, BONE);
        // Curved silver blade instead of a stack of disconnected blocks.
        beam(buffer, matrix, -0.31f, -0.32f, 0.12f, -0.31f, 1.00f, 0.12f, 0.038f, WOOD);
        beam(buffer, matrix, -0.36f, 0.93f, 0.12f, -0.04f, 1.04f, 0.12f, 0.074f, BONE);
        beam(buffer, matrix, -0.04f, 1.04f, 0.12f, 0.17f, 0.98f, 0.12f, 0.065f, 0xFFBDBAC7);
        beam(buffer, matrix, 0.17f, 0.98f, 0.12f, 0.29f, 0.79f, 0.12f, 0.046f, 0xFF9895A8);
        box(buffer, matrix, -0.31f, 0.91f, 0.12f, 0.076f, 0.08f, 0.065f, GOLD);
        // Lantern core, metal caps, cage bars and a connected suspension loop.
        beam(buffer, matrix, 0.29f, 0.10f, 0.10f, 0.29f, -0.08f, 0.10f, 0.020f, GOLD);
        box(buffer, matrix, 0.29f, -0.205f, 0.10f, 0.105f, 0.15f, 0.105f, 0xFFFFD77B);
        box(buffer, matrix, 0.29f, -0.105f, 0.10f, 0.19f, 0.045f, 0.19f, 0xFF7B653B);
        box(buffer, matrix, 0.29f, -0.305f, 0.10f, 0.19f, 0.045f, 0.19f, 0xFF7B653B);
        for (int side : new int[]{-1, 1}) {
            for (int front : new int[]{-1, 1}) box(buffer, matrix, 0.29f + side * 0.075f, -0.205f, 0.10f + front * 0.075f,
                    0.022f, 0.20f, 0.022f, GOLD);
        }
        for (int i = 0; i < 4; i++) {
            float angle = time * 1.3f + i * (float) (Math.PI / 2);
            float x = 0.29f + (float) Math.cos(angle) * 0.15f;
            float y = -0.23f + (float) Math.sin(angle * 1.4f) * 0.12f;
            box(buffer, matrix, x, y, 0.15f, 0.025f, 0.025f, 0.025f, 0xFFFFC763);
        }
    }
}
