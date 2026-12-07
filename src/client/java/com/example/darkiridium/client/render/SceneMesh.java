package com.example.darkiridium.client.render;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.darkvisuals.client.util.renderer.RenderStateGuard;
import dev.darkvisuals.compat.BufferRenderer;
import dev.darkvisuals.compat.RenderSystem;
import dev.darkvisuals.compat.ShaderProgramKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;

/** Colored triangle meshes shared by attachments, previews and world effects. */
public final class SceneMesh {
    public static final int INK = 0x141413, CREAM = 0xFAF9F5, GRAY = 0xB0AEA5, PAPER = 0xE8E6DC;
    public static final int ORANGE = 0xD97757, BLUE = 0x6A9BCC, SAGE = 0x788C5D;
    public static final double TAU = Math.PI * 2;
    public static final Vec3 UP = new Vec3(0, 1, 0);
    private static final Vec3 LIGHT = new Vec3(-.35, .72, -.6).normalize();

    public record Vertex(Vec3 position, Vec3 normal, int color) {}
    public record Face(Vertex a, Vertex b, Vertex c) {}

    private SceneMesh() {}

    public static int alpha(int color, double opacity) {
        return (int) Math.round(255 * Math.clamp(opacity, 0, 1)) << 24 | (color & 0xFFFFFF);
    }

    public static int mix(int a, int b, double weight) {
        return mixChannel(a >> 16, b >> 16, weight) << 16
                | mixChannel(a >> 8, b >> 8, weight) << 8 | mixChannel(a, b, weight);
    }

    private static int mixChannel(int a, int b, double t) {
        return (int) Math.round((a & 255) * (1 - t) + (b & 255) * t);
    }

    public static int lit(int color, Vec3 normal, Vec3 light) {
        double shade = .56 * (1 - Math.max(0, normal.dot(light)));
        return color & 0xFF000000 | mix(color, INK, shade);
    }

    public static Vec3 point(double x, double y, double z) { return new Vec3(x, y, z); }

    public static Vec3 polar(double radius, double angle) {
        return point(Math.cos(angle) * radius, 0, Math.sin(angle) * radius);
    }

    public static final class Builder {
        private final List<Face> faces = new ArrayList<>();

        public List<Face> bake() { return List.copyOf(faces); }
        public void append(List<Face> mesh) { faces.addAll(mesh); }

        public void triangle(Vec3 a, Vec3 b, Vec3 c, int color) {
            Vec3 normal = b.subtract(a).cross(c.subtract(a)).normalize();
            if (normal.lengthSqr() > 0) triangle(new Vertex(a, normal, color), new Vertex(b, normal, color), new Vertex(c, normal, color));
        }

        public void triangle(Vertex a, Vertex b, Vertex c) { faces.add(new Face(a, b, c)); }

        public void quad(Vertex a, Vertex b, Vertex c, Vertex d) {
            triangle(a, b, c);
            triangle(a, c, d);
        }

        public void add(List<Face> mesh, Vec3 origin, Vec3 scale, double yaw, double opacity) {
            add(mesh, origin, scale, yaw, 0, opacity);
        }

        public void add(List<Face> mesh, Vec3 origin, Vec3 scale, double yaw, double pitch, double opacity) {
            if (opacity <= 0) return;
            float rotation = (float) yaw;
            float tilt = (float) pitch;
            for (Face f : mesh) triangle(transform(f.a, origin, scale, rotation, tilt, opacity),
                    transform(f.b, origin, scale, rotation, tilt, opacity), transform(f.c, origin, scale, rotation, tilt, opacity));
        }

        private static Vertex transform(Vertex v, Vec3 origin, Vec3 scale, float yaw, float pitch, double opacity) {
            Vec3 p = v.position.multiply(scale.x, scale.y, scale.z).xRot(pitch).yRot(yaw).add(origin);
            Vec3 n = v.normal.multiply(1 / scale.x, 1 / scale.y, 1 / scale.z).xRot(pitch).yRot(yaw).normalize();
            return new Vertex(p, n, alpha(v.color, opacity * (v.color >>> 24) / 255));
        }

        public void box(Vec3 center, double rx, double ry, double rz, int color) {
            block(center, point(rx, 0, 0), point(0, ry, 0), point(0, 0, rz), color);
        }

        /** A closed block; the three vectors are its oriented half-axes. */
        public void block(Vec3 center, Vec3 x, Vec3 y, Vec3 z, int color) {
            Vec3[] p = new Vec3[8];
            for (int i = 0; i < 8; i++) p[i] = center.add(x.scale((i & 1) == 0 ? -1 : 1))
                    .add(y.scale((i & 2) == 0 ? -1 : 1)).add(z.scale((i & 4) == 0 ? -1 : 1));
            int[][] sides = {{0,4,6,2},{1,3,7,5},{0,1,5,4},{2,6,7,3},{0,2,3,1},{4,5,7,6}};
            for (int[] s : sides) {
                triangle(p[s[0]], p[s[1]], p[s[2]], color);
                triangle(p[s[0]], p[s[2]], p[s[3]], color);
            }
        }

        public void beam(Vec3 start, Vec3 end, double width, double depth, int color) {
            Vec3 y = end.subtract(start);
            if (y.lengthSqr() < 1e-12) return;
            Vec3 x = y.normalize().cross(Math.abs(y.normalize().y) < .95 ? UP : point(0, 0, 1)).normalize();
            Vec3 z = x.cross(y).normalize();
            block(start.lerp(end, .5), x.scale(width), y.scale(.5), z.scale(depth), color);
        }

        public void frame(Vec3 center, Vec3 x, Vec3 y, double thickness, int color) {
            Vec3 a = center.subtract(x).subtract(y), b = center.add(x).subtract(y);
            Vec3 c = center.add(x).add(y), d = center.subtract(x).add(y);
            beam(a,b,thickness,thickness,color); beam(b,c,thickness,thickness,color);
            beam(c,d,thickness,thickness,color); beam(d,a,thickness,thickness,color);
        }

        public void oval(Vec3 center, double rx, double ry, double rz, int detail, int color) {
            int rows = detail / 2;
            for (int y = 0; y < rows; y++) for (int x = 0; x < detail; x++) {
                quad(ovalVertex(center, rx, ry, rz, Math.PI * y / rows, TAU * x / detail, color),
                        ovalVertex(center, rx, ry, rz, Math.PI * (y + 1) / rows, TAU * x / detail, color),
                        ovalVertex(center, rx, ry, rz, Math.PI * (y + 1) / rows, TAU * (x + 1) / detail, color),
                        ovalVertex(center, rx, ry, rz, Math.PI * y / rows, TAU * (x + 1) / detail, color));
            }
        }

        private static Vertex ovalVertex(Vec3 center, double rx, double ry, double rz, double phi, double theta, int color) {
            Vec3 sphere = point(Math.sin(phi) * Math.cos(theta), Math.cos(phi), Math.sin(phi) * Math.sin(theta));
            return new Vertex(center.add(sphere.multiply(rx, ry, rz)), sphere.multiply(1 / rx, 1 / ry, 1 / rz).normalize(), color);
        }

        /** Continuous frame along a tube, with rounded or tapered profiles at each sample. */
        public void tube(List<Vec3> path, double[] radii, int sides, int color, boolean closed) {
            int count = path.size();
            Vertex[][] ring = new Vertex[count][sides];
            Vec3 frame = null;
            for (int i = 0; i < count; i++) {
                Vec3 previous = path.get(i > 0 ? i - 1 : closed ? count - 1 : i);
                Vec3 next = path.get(i + 1 < count ? i + 1 : closed ? 0 : i);
                Vec3 tangent = next.subtract(previous).normalize();
                if (frame != null) frame = frame.subtract(tangent.scale(frame.dot(tangent))).normalize();
                if (frame == null || frame.lengthSqr() < .1) {
                    frame = tangent.cross(Math.abs(tangent.y) < .9 ? UP : point(1, 0, 0)).normalize();
                }
                Vec3 across = tangent.cross(frame);
                for (int j = 0; j < sides; j++) {
                    double angle = TAU * j / sides;
                    Vec3 normal = frame.scale(Math.cos(angle)).add(across.scale(Math.sin(angle)));
                    ring[i][j] = new Vertex(path.get(i).add(normal.scale(radii[i])), normal, color);
                }
            }
            for (int i = 0; i < (closed ? count : count - 1); i++) {
                int next = (i + 1) % count;
                for (int j = 0; j < sides; j++) {
                    int across = (j + 1) % sides;
                    quad(ring[i][j], ring[next][j], ring[next][across], ring[i][across]);
                }
            }
        }

        public void cord(List<Vec3> path, double radius, int color) {
            double[] radii = new double[path.size()];
            java.util.Arrays.fill(radii, radius);
            tube(path, radii, 7, color, false);
        }

        public void loop(Vec3 center, Vec3 axisA, Vec3 axisB, double thickness, int steps, int color) {
            List<Vec3> ring = new ArrayList<>(steps);
            double[] sizes = new double[steps];
            for (int i = 0; i < steps; i++) {
                double a = TAU * i / steps;
                ring.add(center.add(axisA.scale(Math.cos(a))).add(axisB.scale(Math.sin(a))));
                sizes[i] = thickness;
            }
            tube(ring, sizes, 6, color, true);
        }

        /** Soft circular sprite with a solid center and a feathered geometric edge. */
        public void mote(Vec3 center, Vec3 right, Vec3 up, double radius, int color) {
            Vertex core = new Vertex(center, Vec3.ZERO, color);
            Vertex[] inside = new Vertex[16], outside = new Vertex[16];
            for (int i = 0; i < inside.length; i++) {
                double angle = TAU * i / inside.length;
                Vec3 ray = right.scale(Math.cos(angle)).add(up.scale(Math.sin(angle))).scale(radius);
                inside[i] = new Vertex(center.add(ray.scale(.6)), Vec3.ZERO, color);
                outside[i] = new Vertex(center.add(ray), Vec3.ZERO, color & 0xFFFFFF);
            }
            for (int i = 0; i < inside.length; i++) {
                int next = (i + 1) % inside.length;
                triangle(core, inside[i], inside[next]);
                quad(inside[i], outside[i], outside[next], inside[next]);
            }
        }

        public void drawWorld(PoseStack pose, boolean solid) {
            draw(pose, Minecraft.getInstance().gameRenderer.getMainCamera().position(), solid);
        }

        public void draw(PoseStack pose, Vec3 origin, boolean solid) {
            if (faces.isEmpty()) return;
            try (var ignored = new RenderStateGuard()) {
                RenderSystem.enableDepthTest();
                RenderSystem.disableCull();
                RenderSystem.depthMask(solid);
                RenderSystem.enableBlend();
                RenderSystem.defaultBlendFunc();
                RenderSystem.setShaderColor(1, 1, 1, 1);
                RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
                var matrix = pose.last().pose();
                var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
                for (Face face : faces) {
                    emitWorld(buffer, matrix, face.a, origin);
                    emitWorld(buffer, matrix, face.b, origin);
                    emitWorld(buffer, matrix, face.c, origin);
                }
                BufferRenderer.drawWithGlobalProgram(buffer.build());
            }
        }
    }

    private static void emitWorld(VertexConsumer output, org.joml.Matrix4f matrix, Vertex v, Vec3 origin) {
        Vec3 p = v.position.subtract(origin);
        output.addVertex(matrix, (float) p.x, (float) p.y, (float) p.z)
                .setColor(v.normal.lengthSqr() == 0 ? v.color : lit(v.color, v.normal, LIGHT));
    }

    public static void submitEntity(List<Face> faces, PoseStack.Pose pose, VertexConsumer output, int light, float opacity) {
        for (Face face : faces) {
            emitEntity(face.a, pose, output, light, opacity);
            emitEntity(face.b, pose, output, light, opacity);
            emitEntity(face.c, pose, output, light, opacity);
            emitEntity(face.c, pose, output, light, opacity);
        }
    }

    private static void emitEntity(Vertex v, PoseStack.Pose pose, VertexConsumer output, int light, float opacity) {
        output.addVertex(pose.pose(), (float) v.position.x / 16, (float) v.position.y / 16, (float) v.position.z / 16)
                .setColor(alpha(v.color, opacity * (v.color >>> 24) / 255)).setUv(.5f, .5f)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light)
                .setNormal(pose, (float) v.normal.x, (float) v.normal.y, (float) v.normal.z);
    }
}
