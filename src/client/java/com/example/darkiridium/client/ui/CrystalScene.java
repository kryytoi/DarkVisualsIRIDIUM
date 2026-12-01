package com.example.darkiridium.client.ui;

import net.minecraft.client.gui.GuiGraphics;
import org.joml.Matrix3x2f;
import org.joml.Matrix4f;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** A mineral cluster lit in 3D and projected into the GUI without a separate render target. */
public final class CrystalScene {
    public static final int MAX_PRIMITIVES = 640;

    public record SceneBounds(int x, int y, int width, int height, float centerX, float centerY, float size) {}
    private record Point(float x, float y) {}
    private record Surface(List<Vector3f> corners, boolean stone, float tint) {}
    private record Face(List<Vector3f> corners, Vector3f normal, float depth, boolean stone, float tint) {}

    private static final Vector3f KEY = new Vector3f(-0.66f, -0.83f, 0.72f).normalize();
    private static final Vector3f RIM = new Vector3f(0.9f, -0.24f, 0.08f).normalize();
    private static final Vector3f EYE = new Vector3f(0, 0, 7);
    private static final List<Surface> CLUSTER = createCluster();

    private CrystalScene() {}

    public static SceneBounds bounds(int width, int height, int left) {
        int x = Math.clamp(left, 0, Math.max(0, width));
        int sceneWidth = Math.max(0, width - x);
        int sceneHeight = Math.max(0, height);
        return new SceneBounds(x, 0, sceneWidth, sceneHeight, x + sceneWidth * .50f, sceneHeight * .45f,
                Math.min(sceneHeight * .165f, sceneWidth * .207f));
    }

    static void render(GuiGraphics graphics, SceneBounds bounds, float pointerX, float pointerY) {
        render(graphics, bounds, pointerX, pointerY, 0, 0);
    }

    static void render(GuiGraphics graphics, SceneBounds bounds, float pointerX, float pointerY,
                       float idlePhase, float impulse) {
        buildMesh(bounds, pointerX, pointerY, idlePhase, impulse, CrystalPalette.selected(),
                new Matrix3x2f(graphics.pose())).submit(graphics);
    }

    static GuiMesh buildMesh(SceneBounds bounds, float pointerX, float pointerY, CrystalPalette palette, Matrix3x2f pose) {
        return buildMesh(bounds, pointerX, pointerY, 0, 0, palette, pose);
    }

    static GuiMesh buildMesh(SceneBounds bounds, float pointerX, float pointerY, float idlePhase, float impulse,
                             CrystalPalette palette, Matrix3x2f pose) {
        GuiMesh mesh = new GuiMesh(pose, bounds.x(), bounds.y(), bounds.width(), bounds.height());
        if (bounds.size() < 1) return mesh;

        float kick = Math.clamp(impulse, 0f, 1f);
        backdrop(mesh, bounds, kick);
        float driftYaw = (float) Math.sin(idlePhase * .72f) * .045f;
        float driftPitch = (float) Math.sin(idlePhase * .47f) * .022f;
        float kickYaw = (float) Math.sin(kick * Math.PI) * .14f;
        float kickPitch = -kick * .05f;
        float yaw = -.12f + Math.clamp(pointerX, -.5f, .5f) * .20f + driftYaw + kickYaw;
        float pitch = -.12f + Math.clamp(pointerY, -.5f, .5f) * .10f + driftPitch + kickPitch;
        var view = new Matrix4f().rotateX(pitch).rotateY(yaw);
        List<Face> faces = new ArrayList<>(CLUSTER.size());
        for (Surface surface : CLUSTER) {
            var vertices = surface.corners().stream().map(p -> view.transformPosition(p, new Vector3f())).toList();
            var a = vertices.get(0);
            var normal = new Vector3f(vertices.get(1)).sub(a).cross(new Vector3f(vertices.get(2)).sub(a)).normalize();
            if (normal.dot(new Vector3f(EYE).sub(a)) <= 0) continue;
            float depth = 0;
            for (var vertex : vertices) depth += vertex.z;
            faces.add(new Face(vertices, normal, depth / vertices.size(), surface.stone(), surface.tint()));
        }
        faces.sort(Comparator.comparingDouble(Face::depth));
        for (Face face : faces) drawFace(mesh, bounds, face, palette);
        return mesh;
    }

    private static void backdrop(GuiMesh mesh, SceneBounds bounds, float impulse) {
        float size = bounds.size();
        mesh.halo(bounds.centerX(), bounds.centerY() + size * .10f, size * 2.08f, size * 1.77f,
                IridiumUi.opacity(MainMenuStyle.VIOLET, .11f + .06f * impulse));
        mesh.halo(bounds.centerX(), bounds.centerY() + size * 1.26f, size * 1.31f, size * .24f,
                IridiumUi.opacity(MainMenuStyle.BACKGROUND, .65f));
    }

    private static void drawFace(GuiMesh mesh, SceneBounds bounds, Face face, CrystalPalette palette) {
        float light = Math.max(0, face.normal().dot(KEY));
        float rim = Math.max(0, face.normal().dot(RIM));
        int dark = face.stone() ? MainMenuStyle.SURFACE : palette.shadow();
        int mid = face.stone() ? MainMenuStyle.RAISED : palette.body();
        int bright = face.stone() ? MainMenuStyle.DIVIDER : palette.highlight();
        float tone = Math.clamp(.29f + light * .49f + rim * .18f + face.tint() * .47f, 0, 1);
        var vertices = face.corners();
        Point first = project(vertices.getFirst(), bounds);
        int firstColor = facetColor(vertices.getFirst(), dark, mid, bright, tone, face.stone());
        for (int i = 1; i + 1 < vertices.size(); i++) {
            Vector3f v = vertices.get(i), next = vertices.get(i + 1);
            Point b = project(v, bounds), c = project(next, bounds);
            // The view-space culling test faces +Z. The GUI's downward Y requires reversed winding.
            mesh.triangle(first.x(), first.y(), c.x(), c.y(), b.x(), b.y(), firstColor,
                    facetColor(next, dark, mid, bright, tone, face.stone()),
                    facetColor(v, dark, mid, bright, tone, face.stone()));
        }
    }

    private static int facetColor(Vector3f vertex, int dark, int mid, int bright, float tone, boolean stone) {
        float height = Math.clamp((.9f - vertex.y) * .45f, 0, 1);
        float body = Math.clamp(tone * .83f + height * .25f, 0, 1);
        int pigment = IridiumUi.blend(dark, mid, body);
        float reflection = Math.clamp((tone - .26f) * .55f + height * .21f, 0, stone ? .35f : .55f);
        return IridiumUi.blend(pigment, bright, reflection);
    }

    private static Point project(Vector3f p, SceneBounds bounds) {
        float scale = bounds.size() * EYE.z / (EYE.z - p.z);
        return new Point(bounds.centerX() + p.x * scale, bounds.centerY() + p.y * scale);
    }

    private static List<Surface> createCluster() {
        List<Surface> surfaces = new ArrayList<>();
        addBedrock(surfaces);
        crystal(surfaces, new Vector3f(-.01f, .93f, -.12f), .33f, 2.29f, .93f, 6, .09f, -.10f, .12f);
        crystal(surfaces, new Vector3f(-.34f, .93f, -.34f), .25f, 1.66f, 1.0f, 6, -.45f, -.22f, -.01f);
        crystal(surfaces, new Vector3f(.32f, .88f, -.27f), .25f, 1.78f, .80f, 6, .40f, -.08f, -.07f);
        crystal(surfaces, new Vector3f(.45f, .95f, .30f), .27f, 1.21f, 1.0f, 6, .62f, .16f, .04f);
        crystal(surfaces, new Vector3f(-.49f, .98f, .35f), .24f, 1.03f, .88f, 6, -.44f, .13f, .02f);
        crystal(surfaces, new Vector3f(.04f, 1.00f, .51f), .20f, .86f, .84f, 6, -.16f, .32f, -.10f);
        return List.copyOf(surfaces);
    }

    private static void addBedrock(List<Surface> surfaces) {
        int sides = 9;
        Vector3f[][] rings = new Vector3f[3][sides];
        float[] height = {1.00f, 1.09f, 1.21f};
        float[] radius = {.89f, 1f, .79f};
        var center = new Vector3f(-.08f, .91f, -.03f);
        for (int ring = 0; ring < rings.length; ring++) {
            for (int i = 0; i < sides; i++) {
                double angle = (i + .24) * Math.TAU / sides;
                float stretch = radius[ring] * (1 + (float) Math.sin(i * 2.39 + ring * .8f) * .11f);
                rings[ring][i] = new Vector3f(1.16f * stretch * (float) Math.cos(angle),
                        height[ring] + (float) Math.cos(i * 3.7 + ring) * .042f,
                        .79f * stretch * (float) Math.sin(angle));
            }
        }
        for (int i = 0; i < sides; i++) {
            int next = (i + 1) % sides;
            float tint = (i % 4 - 1) * .035f;
            surfaces.add(new Surface(List.of(center, rings[0][i], rings[0][next]), true, tint));
            for (int ring = 0; ring < rings.length - 1; ring++) {
                var a = rings[ring][i];
                var b = rings[ring + 1][i];
                var c = rings[ring + 1][next];
                var d = rings[ring][next];
                surfaces.add(new Surface(List.of(a, b, c), true, tint));
                surfaces.add(new Surface(List.of(a, c, d), true, tint + .025f));
            }
        }
    }

    private static void crystal(List<Surface> surfaces, Vector3f base, float radius, float height, float depth,
                                int sides, float leanX, float leanZ, float tint) {
        var rotation = new Matrix4f().rotateZ(leanX).rotateX(leanZ);
        Vector3f[] foot = new Vector3f[sides], shoulder = new Vector3f[sides];
        for (int i = 0; i < sides; i++) {
            double angle = (i + .18 + tint * 2) * Math.TAU / sides;
            float variation = 1 + (float) Math.sin(i * 3.4 + radius * 11) * .09f;
            float x = (float) Math.cos(angle) * radius * variation;
            float z = (float) Math.sin(angle) * radius * variation * depth;
            foot[i] = rotation.transformPosition(new Vector3f(x * .86f, 0, z * .86f)).add(base);
            shoulder[i] = rotation.transformPosition(new Vector3f(x, -height * .73f, z)).add(base);
        }
        Vector3f peak = rotation.transformPosition(new Vector3f(radius * -.13f, -height, radius * .16f)).add(base);
        for (int i = 0; i < sides; i++) {
            int next = (i + 1) % sides;
            float facetTint = tint + ((i * 5) % 7 - 3) * .018f;
            surfaces.add(new Surface(List.of(shoulder[i], foot[i], foot[next], shoulder[next]), false, facetTint));
            surfaces.add(new Surface(List.of(peak, shoulder[i], shoulder[next]), false, facetTint + .04f));
        }
    }
}
