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

public final class RobotTentaclesModel {

    private RobotTentaclesModel() {
    }

    private static final int SEGMENTS = 11;
    private static final float PIXEL = 0.0625f;
    private static final float SERVO_STEP = 1.2f;

    private static final float[][] TENTACLES = {
            { -16f, -20f, +34f, +3.4f, 1.05f, 0.0f, 1.00f },
            { +16f, -20f, -34f, -3.4f, 1.05f, 1.6f, 1.00f },
            {  -9f, -14f, +88f, +2.2f, 0.85f, 3.2f, 0.85f },
            {  +9f, -14f, -88f, -2.2f, 0.85f, 4.8f, 0.85f },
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
        renderHub(glow, matrices.last().pose(), sizeSetting, true);
        for (float[] cfg : TENTACLES) {
            renderTentacle(matrices, glow, cfg, animTime, sizeSetting, animated, true);
        }
        BufferRenderer.drawWithGlobalProgram(glow.build());

        RenderSystem.depthMask(true);
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        renderHub(buffer, matrices.last().pose(), sizeSetting, false);
        for (float[] cfg : TENTACLES) {
            renderTentacle(matrices, buffer, cfg, animTime, sizeSetting, animated, false);
        }
        BufferRenderer.drawWithGlobalProgram(buffer.build());

        RenderSystem.enableCull();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        matrices.popPose();
    }

    private static void renderHub(BufferBuilder buffer, Matrix4f m, float size, boolean glowPass) {
        float w = 3.6f * size * (glowPass ? 2.2f : 1.0f) * PIXEL;
        int color = glowPass ? accent(1.4f, 90) : metal(0);
        cube(buffer, m, -w, -w, -w * 0.6f, w, w, w * 0.6f, color);
    }

    private static void renderTentacle(PoseStack matrices, BufferBuilder buffer, float[] cfg,
                                       float animTime, float size, boolean animated, boolean glowPass) {
        float yaw = cfg[0];
        float backX = cfg[1];
        float rollZ = cfg[2];
        float bendZ = cfg[3];
        float lenMul = cfg[4];
        float phase = cfg[5];
        float widthMul = cfg[6];

        matrices.pushPose();
        matrices.mulPose(Axis.YP.rotationDegrees(yaw));
        matrices.mulPose(Axis.XP.rotationDegrees(backX));
        matrices.mulPose(Axis.ZP.rotationDegrees(rollZ));

        float segLen = 2.4f * size * lenMul;
        float widthStart = 3.2f * size * widthMul;
        float widthEnd = 1.1f * size * widthMul;

        int jointColor = glowPass ? accent(1.45f, 70) : accent(1.25f, 255);
        int clawColor = glowPass ? accent(1.2f, 45) : accent(0.65f, 255);

        for (int seg = 0; seg < SEGMENTS; seg++) {
            float t = seg / (float) (SEGMENTS - 1);

            float bend = bendZ;
            float pitch = 0.0f;

            if (animated) {

                float amp = 0.5f + t * 2.0f;
                float wave = Mth.sin(animTime * 0.8f + phase + seg * 0.55f) * amp;
                bend += Math.round(wave / SERVO_STEP) * SERVO_STEP;
                float wavePitch = Mth.cos(animTime * 0.6f + phase + seg * 0.4f) * amp * 0.5f;
                pitch += Math.round(wavePitch / SERVO_STEP) * SERVO_STEP;
            }

            matrices.mulPose(Axis.ZP.rotationDegrees(bend));
            matrices.mulPose(Axis.XP.rotationDegrees(pitch));

            float w = Mth.lerp(t, widthStart, widthEnd) * 0.5f;
            float lenBlocks = segLen * PIXEL;
            Matrix4f matrix = matrices.last().pose();

            if (glowPass) {

                float jw = w * 2.4f;
                cube(buffer, matrix, -jw * PIXEL, 0.0f, -jw * PIXEL, jw * PIXEL, lenBlocks * 0.35f, jw * PIXEL, jointColor);
            } else {
                cube(buffer, matrix, -w * PIXEL, 0.0f, -w * PIXEL, w * PIXEL, lenBlocks * 0.92f, w * PIXEL,
                        seg % 2 == 0 ? metal(0) : metal(1));

                float jw = w * 1.05f;
                cube(buffer, matrix, -jw * PIXEL, lenBlocks * 0.92f, -jw * PIXEL, jw * PIXEL, lenBlocks, jw * PIXEL, jointColor);
            }

            matrices.translate(0.0, lenBlocks, 0.0);
        }

        if (!glowPass) {

            float w = Mth.lerp(1.0f, widthStart, widthEnd) * 0.5f;
            float clawLen = 4.2f * size * lenMul * PIXEL;
            matrices.pushPose();
            matrices.mulPose(Axis.ZP.rotationDegrees(24.0f));
            spike(buffer, matrices.last().pose(), w * 0.55f * PIXEL, clawLen, clawColor);
            matrices.popPose();
            matrices.pushPose();
            matrices.mulPose(Axis.ZP.rotationDegrees(-24.0f));
            spike(buffer, matrices.last().pose(), w * 0.55f * PIXEL, clawLen, clawColor);
            matrices.popPose();
        }

        matrices.popPose();
    }

    private static int accent(float brightness, int alpha) {
        java.awt.Color c = dev.darkvisuals.client.managers.ThemeManager.getInstance()
                .getCurrentTheme().getAccentColor();
        int r = Math.min(255, (int) (c.getRed() * brightness));
        int g = Math.min(255, (int) (c.getGreen() * brightness));
        int b = Math.min(255, (int) (c.getBlue() * brightness));
        return (alpha << 24) | (r << 16) | (g << 8) | b;
    }

    private static int metal(int variant) {

        return variant == 0 ? 0xFF363B44 : 0xFF4A505C;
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
