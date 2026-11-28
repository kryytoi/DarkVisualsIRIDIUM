package dev.darkvisuals.client.util.renderer;

import com.mojang.blaze3d.vertex.BufferBuilder;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Closed, shaded geometry; only appends vertices to an existing QUADS buffer. */
public final class LowPolyMesh {
    private LowPolyMesh() {}

    public static void box(BufferBuilder b, Matrix4f m, float x, float y, float z,
                           float width, float height, float depth, int color) {
        float x0 = x - width / 2, x1 = x + width / 2;
        float y0 = y - height / 2, y1 = y + height / 2;
        float z0 = z - depth / 2, z1 = z + depth / 2;
        quad(b, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, shade(color, 0.95f));
        quad(b, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, shade(color, 0.74f));
        quad(b, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, shade(color, 0.82f));
        quad(b, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, shade(color, 0.88f));
        quad(b, m, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, shade(color, 1.13f));
        quad(b, m, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, shade(color, 0.62f));
    }

    public static void beam(BufferBuilder b, Matrix4f m, float x0, float y0, float z0,
                            float x1, float y1, float z1, float thickness, int color) {
        Vector3f direction = new Vector3f(x1 - x0, y1 - y0, z1 - z0);
        float length = direction.length();
        if (length < 0.0001f) return;
        Matrix4f local = new Matrix4f(m).translate((x0 + x1) / 2, (y0 + y1) / 2, (z0 + z1) / 2)
                .rotate(new Quaternionf().rotationTo(new Vector3f(0, 1, 0), direction.div(length)));
        box(b, local, 0, 0, 0, thickness, length, thickness, color);
    }

    public static void ring(BufferBuilder b, Matrix4f m, float x, float y, float z,
                            float radius, float thickness, int color) {
        for (int i = 0; i < 40; i++) {
            double a = i * Math.PI / 20;
            double next = (i + 1) * Math.PI / 20;
            beam(b, m, x + (float) Math.sin(a) * radius, y, z + (float) Math.cos(a) * radius,
                    x + (float) Math.sin(next) * radius, y, z + (float) Math.cos(next) * radius,
                    thickness, color);
        }
    }

    /** A ribbed, solid pumpkin with a single carved face looking along +Z. */
    public static void pumpkin(BufferBuilder b, Matrix4f matrix, float width, float height, float depth) {
        Matrix4f m = new Matrix4f(matrix).scale(width, height, depth);
        float[] ys = {0.03f, 0.13f, 0.32f, 0.59f, 0.75f, 0.82f};
        float[] radii = {0.28f, 0.42f, 0.47f, 0.47f, 0.40f, 0.27f};
        int sides = 16;
        for (int ring = 0; ring < ys.length - 1; ring++) {
            for (int side = 0; side < sides; side++) {
                float a = (float) (side * Math.PI * 2 / sides);
                float next = (float) ((side + 1) * Math.PI * 2 / sides);
                int color = shade(side % 2 == 0 ? 0xFFEA8429 : 0xFFC6641A,
                        0.78f + 0.20f * (float) Math.cos(a - 0.7f) + ring * 0.05f);
                quad(b, m,
                        (float) Math.sin(a) * radii[ring], ys[ring], (float) Math.cos(a) * radii[ring],
                        (float) Math.sin(next) * radii[ring], ys[ring], (float) Math.cos(next) * radii[ring],
                        (float) Math.sin(next) * radii[ring + 1], ys[ring + 1], (float) Math.cos(next) * radii[ring + 1],
                        (float) Math.sin(a) * radii[ring + 1], ys[ring + 1], (float) Math.cos(a) * radii[ring + 1], color);
            }
        }
        for (int side = 0; side < sides; side++) {
            double a = side * Math.PI * 2 / sides, next = (side + 1) * Math.PI * 2 / sides;
            for (int end : new int[]{0, ys.length - 1}) {
                quad(b, m, 0, ys[end], 0,
                        (float) Math.sin(a) * radii[end], ys[end], (float) Math.cos(a) * radii[end],
                        (float) Math.sin(next) * radii[end], ys[end], (float) Math.cos(next) * radii[end],
                        0, ys[end], 0, end == 0 ? 0xFF9A4815 : 0xFFF49B3B);
            }
        }
        box(b, m, 0, 0.90f, 0, 0.13f, 0.19f, 0.12f, 0xFF658440);
        box(b, m, 0.05f, 0.98f, 0, 0.16f, 0.055f, 0.08f, 0xFF7B9949);
        for (int side : new int[]{-1, 1}) {
            box(b, m, side * 0.17f, 0.56f, 0.445f, 0.14f, 0.12f, 0.025f, 0xFF281408);
            box(b, m, side * 0.17f, 0.55f, 0.461f, 0.075f, 0.045f, 0.012f, 0xFFFFC357);
        }
        box(b, m, 0, 0.32f, 0.466f, 0.39f, 0.075f, 0.025f, 0xFF281408);
        box(b, m, -0.22f, 0.36f, 0.431f, 0.075f, 0.11f, 0.025f, 0xFF281408);
        box(b, m, 0.22f, 0.36f, 0.431f, 0.075f, 0.11f, 0.025f, 0xFF281408);
        box(b, m, 0.08f, 0.35f, 0.481f, 0.065f, 0.04f, 0.015f, 0xFFF49B3B);
    }

    public static int shade(int color, float factor) {
        int r = Math.max(0, Math.min(255, (int) (((color >>> 16) & 255) * factor)));
        int g = Math.max(0, Math.min(255, (int) (((color >>> 8) & 255) * factor)));
        int b = Math.max(0, Math.min(255, (int) ((color & 255) * factor)));
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    public static int mix(int a, int b, float amount) {
        float t = Math.max(0, Math.min(1, amount));
        int r = (int) (((a >>> 16) & 255) * (1 - t) + ((b >>> 16) & 255) * t);
        int g = (int) (((a >>> 8) & 255) * (1 - t) + ((b >>> 8) & 255) * t);
        int blue = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | (r << 16) | (g << 8) | blue;
    }

    public static void quad(BufferBuilder b, Matrix4f m,
                            float x0, float y0, float z0, float x1, float y1, float z1,
                            float x2, float y2, float z2, float x3, float y3, float z3, int color) {
        vertex(b, m, x0, y0, z0, color);
        vertex(b, m, x1, y1, z1, color);
        vertex(b, m, x2, y2, z2, color);
        vertex(b, m, x3, y3, z3, color);
    }

    private static void vertex(BufferBuilder b, Matrix4f m, float x, float y, float z, int color) {
        b.addVertex(m, x, y, z).setColor((color >>> 16) & 255, (color >>> 8) & 255, color & 255, color >>> 24);
    }
}
