package dev.darkvisuals.client.util.models;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

public final class KaguneModel {

    private KaguneModel() {
    }

    private static int themeColor(float brightness, int alpha) {
        java.awt.Color c = dev.darkvisuals.client.managers.ThemeManager.getInstance()
                .getCurrentTheme().getAccentColor();
        int r = Math.min(255, (int) (c.getRed() * brightness));
        int g = Math.min(255, (int) (c.getGreen() * brightness));
        int b = Math.min(255, (int) (c.getBlue() * brightness));
        return (alpha << 24) | (r << 16) | (g << 8) | b;
    }

    private static final int SEGMENTS = 12;
    private static final float PIXEL = 0.0625f;

    private static final float[][] TENTACLES = {

            {  -14f,  -18f,   +38f,    +4.2f,    1.00f,  0.0f },
            {  +14f,  -18f,   -38f,    -4.2f,    1.00f,  1.6f },
            {  -10f,  -12f,  +112f,    +2.6f,    0.82f,  3.2f },
            {  +10f,  -12f,  -112f,    -2.6f,    0.82f,  4.8f },
    };

    public static void render(Player player, float tickDelta, PoseStack matrices, Vec3 cameraPos,
                              float animTime, float sizeSetting, boolean animated) {
        if (!player.isAlive() || player.isInvisible()) return;
        if (player.isFallFlying() || player.getPose() == Pose.SWIMMING || player.isVisuallySwimming()) return;

        float bodyYaw = Mth.rotLerp(tickDelta, player.yBodyRotO, player.yBodyRot);

        double px = Mth.lerp(tickDelta, player.xo, player.getX()) - cameraPos.x;
        double py = Mth.lerp(tickDelta, player.yo, player.getY()) - cameraPos.y;
        double pz = Mth.lerp(tickDelta, player.zo, player.getZ()) - cameraPos.z;

        matrices.pushPose();
        matrices.translate(px, py, pz);
        matrices.mulPose(Axis.YP.rotationDegrees(-bodyYaw));

        float backY = player.isShiftKeyDown() ? 0.80f : 1.05f;
        matrices.translate(0.0, backY, -0.30);
        if (player.isShiftKeyDown()) {
            matrices.mulPose(Axis.XP.rotationDegrees(24.0f));
        }

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        RenderSystem.depthMask(false);
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE);
        BufferBuilder glow = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (float[] cfg : TENTACLES) {
            renderTentacle(matrices, glow, cfg, animTime, sizeSetting, animated, true);
        }
        BufferRenderer.drawWithGlobalProgram(glow.build());

        RenderSystem.depthMask(true);
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        for (float[] cfg : TENTACLES) {
            renderTentacle(matrices, buffer, cfg, animTime, sizeSetting, animated, false);
        }
        BufferRenderer.drawWithGlobalProgram(buffer.build());

        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        matrices.popPose();
    }

    private static void renderTentacle(PoseStack matrices, BufferBuilder buffer, float[] cfg,
                                       float animTime, float size, boolean animated, boolean glowPass) {
        float yaw = cfg[0];
        float backX = cfg[1];
        float rollZ = cfg[2];
        float bendZ = cfg[3];
        float lenMul = cfg[4];
        float phase = cfg[5];

        matrices.pushPose();

        matrices.mulPose(Axis.YP.rotationDegrees(yaw));
        matrices.mulPose(Axis.XP.rotationDegrees(backX));
        matrices.mulPose(Axis.ZP.rotationDegrees(rollZ));

        float widthMul = glowPass ? 2.1f : 1.0f;
        float segLen = 2.6f * size * lenMul;
        float widthStart = 3.4f * size * widthMul;
        float widthEnd = 0.9f * size * widthMul;

        int colorRoot = glowPass ? themeColor(1.25f, 60) : themeColor(1.0f, 255);
        int colorTip  = glowPass ? themeColor(1.10f, 35) : themeColor(0.45f, 255);
        int colorSpike = glowPass ? themeColor(1.10f, 35) : themeColor(0.30f, 255);

        for (int seg = 0; seg < SEGMENTS; seg++) {
            float t = seg / (float) (SEGMENTS - 1);

            float bend = bendZ;
            float pitch = 0.0f;

            if (animated) {

                float amp = 0.6f + t * 2.4f;
                bend += Mth.sin(animTime * 0.9f + phase + seg * 0.45f) * amp;
                pitch = Mth.cos(animTime * 0.7f + phase + seg * 0.35f) * amp * 0.5f;
            }

            matrices.mulPose(Axis.ZP.rotationDegrees(bend));
            matrices.mulPose(Axis.XP.rotationDegrees(pitch));

            float w = Mth.lerp(t, widthStart, widthEnd) * 0.5f;
            int color = lerpColor(t, colorRoot, colorTip);

            Matrix4f matrix = matrices.last().pose();
            float lenBlocks = segLen * PIXEL;
            cube(buffer, matrix, -w * PIXEL, 0.0f, -w * PIXEL, w * PIXEL, lenBlocks, w * PIXEL, color);

            matrices.translate(0.0, lenBlocks, 0.0);
        }

        float tipW = widthEnd * 0.6f * PIXEL;
        float tipLen = 5.5f * size * lenMul * PIXEL;
        spike(buffer, matrices.last().pose(), tipW, tipLen, colorSpike);

        matrices.popPose();
    }

    private static void spike(BufferBuilder buffer, Matrix4f m, float w, float len, int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = (color >> 24) & 0xFF;

        quad(buffer, m, -w, 0, -w,  w, 0, -w,  0, len, 0,  0, len, 0, r, g, b, a);
        quad(buffer, m,  w, 0,  w, -w, 0,  w,  0, len, 0,  0, len, 0, r, g, b, a);
        quad(buffer, m, -w, 0,  w, -w, 0, -w,  0, len, 0,  0, len, 0, r, g, b, a);
        quad(buffer, m,  w, 0, -w,  w, 0,  w,  0, len, 0,  0, len, 0, r, g, b, a);

        quad(buffer, m, -w, 0, -w, -w, 0,  w,  w, 0,  w,  w, 0, -w, r, g, b, a);
    }

    private static int lerpColor(float t, int from, int to) {
        int a = (int) Mth.lerpInt(t, (from >> 24) & 0xFF, (to >> 24) & 0xFF);
        int r = (int) Mth.lerpInt(t, (from >> 16) & 0xFF, (to >> 16) & 0xFF);
        int g = (int) Mth.lerpInt(t, (from >> 8) & 0xFF, (to >> 8) & 0xFF);
        int b = (int) Mth.lerpInt(t, from & 0xFF, to & 0xFF);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static void cube(BufferBuilder buffer, Matrix4f m,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = (color >> 24) & 0xFF;

        quad(buffer, m, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, r, g, b, a);

        quad(buffer, m, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, r, g, b, a);

        quad(buffer, m, x1, y0, z1, x0, y0, z1, x0, y0, z0, x1, y0, z0, r, g, b, a);

        quad(buffer, m, x1, y1, z0, x0, y1, z0, x0, y1, z1, x1, y1, z1, r, g, b, a);

        quad(buffer, m, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, r, g, b, a);

        quad(buffer, m, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, r, g, b, a);
    }

    private static void quad(BufferBuilder buffer, Matrix4f m,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3,
                             int r, int g, int b, int a) {
        buffer.addVertex(m, x0, y0, z0).setColor(r, g, b, a);
        buffer.addVertex(m, x1, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(m, x2, y2, z2).setColor(r, g, b, a);
        buffer.addVertex(m, x3, y3, z3).setColor(r, g, b, a);
    }
}
