package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.events.impl.EventPlayerTick;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.client.util.animations.Animation;
import dev.darkvisuals.client.util.animations.Easing;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class LineGlyphes extends Module {

    private final NumberSetting count = new NumberSetting("Количество", 50, 10, 200, 1);
    private final NumberSetting speed = new NumberSetting("Скорость", 1.0f, 0.1f, 5.0f, 0.1f);
    private final BooleanSetting glow = new BooleanSetting("Свечение", true);
    private final NumberSetting thickness = new NumberSetting("Толщина", 1.5f, 0.5f, 5.0f, 0.1f);

    private final List<Path> paths = new ArrayList<>();
    private final Random random = new Random();

    public LineGlyphes() {
        super("LineGlyphes", Category.Render, "Анимированные линии в 3D пространстве");
        getSettings().add(count);
        getSettings().add(speed);
        getSettings().add(glow);
        getSettings().add(thickness);
    }

    @Override
    public void onDisable() {
        paths.clear();
        super.onDisable();
    }

    @EventHandler
    public void onUpdate(EventPlayerTick event) {
        if (fullNullCheck()) {
            paths.clear();
            return;
        }

        paths.removeIf(Path::isDead);

        for (Path path : paths) {
            path.update(speed.getValue());
        }

        if (paths.size() < count.getValue()) {
            paths.add(new Path(getRandomSpawnPos()));
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (paths.isEmpty() || fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cameraPos = mc.gameRenderer.getMainCamera().position();
        float partialTicks = event.getTickDelta();

        matrices.pushPose();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        GL11.glEnable(GL11.GL_LINE_SMOOTH);

        Color themeColor = ThemeManager.getInstance().getThemeColor();

        RenderSystem.setShader(ShaderProgramKeys.RENDERTYPE_LINES);

        if (glow.getValue()) {
            RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);

            renderPaths(matrices, themeColor, cameraPos, partialTicks, true, 8.0f, 0.04f);
            renderPaths(matrices, themeColor, cameraPos, partialTicks, true, 5.0f, 0.08f);
            renderPaths(matrices, themeColor, cameraPos, partialTicks, true, 2.5f, 0.15f);
            renderPaths(matrices, themeColor, cameraPos, partialTicks, true, 1.35f, 0.22f);
            RenderSystem.defaultBlendFunc();
        }

        renderPaths(matrices, themeColor, cameraPos, partialTicks, false, 1.0f, 1.0f);

        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        RenderSystem.depthMask(true);
        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.lineWidth(1.0f);
        matrices.popPose();
    }

    private void renderPaths(PoseStack matrices, Color color, Vec3 cameraPos, float partialTicks, boolean isGlow, float widthMul, float alphaMul) {
        Matrix4f model = matrices.last().pose();
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH);

        float baseWidth = thickness.getValue();
        RenderSystem.lineWidth(isGlow ? baseWidth * widthMul : baseWidth);

        for (Path path : paths) {
            float alpha = path.getAlpha() * alphaMul;
            if (alpha <= 0.005f) continue;

            List<Vec3> points = path.getPoints(partialTicks);
            if (points.size() < 2) continue;

            if (!mc.gameRenderer.getMainCamera().isDetached()) {
                Vec3 cameraPosRel = points.get(0).subtract(cameraPos);

                float pitch = mc.gameRenderer.getMainCamera().xRot();
                float yaw = mc.gameRenderer.getMainCamera().yRot();

                float f = Mth.cos(-yaw * 0.017453292F - (float) Math.PI);
                float f1 = Mth.sin(-yaw * 0.017453292F - (float) Math.PI);
                float f2 = -Mth.cos(-pitch * 0.017453292F);
                float f3 = Mth.sin(-pitch * 0.017453292F);
                Vec3 actualLookVec = new Vec3(f1 * f2, f3, f * f2);

                if (cameraPosRel.dot(actualLookVec) < 0) {
                    continue;
                }
            }

            for (int i = 0; i < points.size() - 1; i++) {
                Vec3 start = points.get(i);
                Vec3 end = points.get(i + 1);

                float segmentAlpha = alpha * ((float) (i + 1) / points.size());

                int r = color.getRed();
                int g = color.getGreen();
                int b = color.getBlue();
                int a = Mth.clamp((int) (segmentAlpha * 255), 0, 255);

                float dx = (float) (end.x - start.x);
                float dy = (float) (end.y - start.y);
                float dz = (float) (end.z - start.z);
                float len = Mth.sqrt(dx * dx + dy * dy + dz * dz);
                if (len < 0.0001f) continue;
                dx /= len; dy /= len; dz /= len;

                float dashLength = 0.58f;
                float gapLength = 0.34f;
                float cycleLength = dashLength + gapLength;

                if (len <= cycleLength) {
                    buffer.addVertex(model, (float)(start.x - cameraPos.x), (float)(start.y - cameraPos.y), (float)(start.z - cameraPos.z))
                            .setColor(r, g, b, a).setNormal(matrices.last(), dx, dy, dz).setLineWidth(RenderSystem.getShaderLineWidth());
                    buffer.addVertex(model, (float)(end.x - cameraPos.x), (float)(end.y - cameraPos.y), (float)(end.z - cameraPos.z))
                            .setColor(r, g, b, a).setNormal(matrices.last(), dx, dy, dz).setLineWidth(RenderSystem.getShaderLineWidth());
                    continue;
                }

                float t = 0.0f;
                while (t < len) {
                    float dashStart = t;
                    float dashEnd = Math.min(len, t + dashLength);

                    float startFactor = dashStart / len;
                    float endFactor = dashEnd / len;

                    Vec3 dashFrom = new Vec3(
                            start.x + (end.x - start.x) * startFactor,
                            start.y + (end.y - start.y) * startFactor,
                            start.z + (end.z - start.z) * startFactor
                    );
                    Vec3 dashTo = new Vec3(
                            start.x + (end.x - start.x) * endFactor,
                            start.y + (end.y - start.y) * endFactor,
                            start.z + (end.z - start.z) * endFactor
                    );

                    buffer.addVertex(model, (float)(dashFrom.x - cameraPos.x), (float)(dashFrom.y - cameraPos.y), (float)(dashFrom.z - cameraPos.z))
                            .setColor(r, g, b, a).setNormal(matrices.last(), dx, dy, dz).setLineWidth(RenderSystem.getShaderLineWidth());
                    buffer.addVertex(model, (float)(dashTo.x - cameraPos.x), (float)(dashTo.y - cameraPos.y), (float)(dashTo.z - cameraPos.z))
                            .setColor(r, g, b, a).setNormal(matrices.last(), dx, dy, dz).setLineWidth(RenderSystem.getShaderLineWidth());

                    t += cycleLength;
                }
            }
        }

        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }

    private Vec3 getRandomSpawnPos() {
        if (mc.player == null) return Vec3.ZERO;
        double range = 30.0;
        double x = mc.player.getX() + (random.nextDouble() - 0.5) * range * 2;
        double y = mc.player.getY() + (random.nextDouble() - 0.5) * 15;
        double z = mc.player.getZ() + (random.nextDouble() - 0.5) * range * 2;
        return new Vec3(x, y, z);
    }

    private static class Path {
        private final List<Vec3> points = new ArrayList<>();
        private final Animation alphaAnim = new Animation(1200, 1.0, true, Easing.BOTH_SINE);
        private final int maxPoints;
        private boolean removing = false;
        private Vec3 lastDir = Vec3.ZERO;
        private float moveProgress = 0;
        private float prevMoveProgress = 0;

        public Path(Vec3 start) {
            points.add(start);
            this.maxPoints = 12 + new Random().nextInt(15);
        }

        public void update(float speedMul) {
            alphaAnim.update(!removing);

            if (!removing) {
                prevMoveProgress = moveProgress;
                moveProgress += 0.025f * speedMul;
                if (moveProgress >= 1.0f) {
                    prevMoveProgress = 0;
                    moveProgress = 0;
                    addPoint();
                }

                if (points.size() >= maxPoints) {
                    removing = true;
                }
            }
        }

        private void addPoint() {
            Vec3 last = points.get(points.size() - 1);
            Vec3 nextDir = getRandomDir();
            while (nextDir.dot(lastDir) < -0.5) {
                nextDir = getRandomDir();
            }
            lastDir = nextDir;
            points.add(last.add(nextDir.scale(2.5)));
        }

        private Vec3 getRandomDir() {
            int axis = new Random().nextInt(3);
            int dir = new Random().nextBoolean() ? 1 : -1;
            return switch (axis) {
                case 0 -> new Vec3(dir, 0, 0);
                case 1 -> new Vec3(0, dir, 0);
                default -> new Vec3(0, 0, dir);
            };
        }

        private List<Vec3> cachedPoints = new ArrayList<>();
        private float lastPartialTicks = -1;

        public List<Vec3> getPoints(float partialTicks) {
            if (points.size() < 2 || removing) return points;

            if (lastPartialTicks == partialTicks && !cachedPoints.isEmpty()) {
                return cachedPoints;
            }

            if (cachedPoints.size() != points.size()) {
                cachedPoints = new ArrayList<>(points);
            } else {
                for (int i = 0; i < points.size(); i++) {
                    cachedPoints.set(i, points.get(i));
                }
            }

            int lastIdx = cachedPoints.size() - 1;
            Vec3 last = points.get(lastIdx);
            Vec3 prev = points.get(lastIdx - 1);

            float lerpProgress = prevMoveProgress + (moveProgress - prevMoveProgress) * partialTicks;

            double x = prev.x + (last.x - prev.x) * lerpProgress;
            double y = prev.y + (last.y - prev.y) * lerpProgress;
            double z = prev.z + (last.z - prev.z) * lerpProgress;

            cachedPoints.set(lastIdx, new Vec3(x, y, z));
            lastPartialTicks = partialTicks;
            return cachedPoints;
        }

        public float getAlpha() {
            return Mth.clamp(alphaAnim.getValue(), 0, 1);
        }

        public boolean isDead() {
            return removing && alphaAnim.getValue() <= 0.01f;
        }
    }
}
