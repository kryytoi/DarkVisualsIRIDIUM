package dev.darkvisuals.client.util.models;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.client.util.renderer.LowPolyMesh;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

/**
 * Процедурные 3D-модели хэллоуинской косметики.
 * Всё рисуется из боксов POSITION_COLOR — без внешних моделей и текстур,
 * поэтому косметика работает у всех игроков без ресурспака.
 */
public final class HalloweenModels {

    private HalloweenModels() {}

    private static final int ORANGE       = argb(255, 224, 112, 30);
    private static final int ORANGE_DARK  = argb(255, 168, 72, 16);
    private static final int ORANGE_LIGHT = argb(255, 250, 158, 66);
    private static final int STEM         = argb(255, 84, 122, 52);
    private static final int FACE_BLACK   = argb(255, 26, 14, 8);
    private static final int BONE         = argb(255, 232, 228, 214);
    private static final int BONE_DARK    = argb(255, 168, 162, 146);
    private static final int BONE_SHADOW  = argb(255, 112, 106, 96);
    private static final int SPIDER_BODY  = argb(255, 34, 22, 40);
    private static final int SPIDER_HAIR  = argb(255, 58, 40, 66);
    private static final int SPIDER_RED   = argb(255, 214, 42, 42);
    private static final int ZOMBIE_SKIN  = argb(255, 96, 148, 74);
    private static final int ZOMBIE_DARK  = argb(255, 68, 112, 54);
    private static final int ZOMBIE_SHIRT = argb(255, 46, 82, 118);
    private static final int LAMP_GLOW    = argb(255, 255, 196, 92);
    private static final int WOOD         = argb(255, 74, 50, 30);
    private static final int CANDY_RED    = argb(255, 214, 58, 58);
    private static final int CANDY_BLUE   = argb(255, 62, 122, 210);
    private static final int CANDY_GREEN  = argb(255, 92, 180, 82);

    public static void renderSpider(Player player, float tickDelta, PoseStack matrices, Vec3 cameraPos) {
        if (!canRender(player)) return;
        float anim = (player.tickCount + tickDelta) * 0.08f;
        begin(player, tickDelta, matrices, cameraPos);
        try {
            Matrix4f m = matrices.last().pose();
            BufferBuilder b = beginBuffer();

            float breathe = 1f + Mth.sin(anim * 2.2f) * 0.04f;
            float z = -0.34f;
            float y = 1.12f;

            // брюшко и головогрудь, плотно прижатые к спине
            box(b, m, 0f, y, z, 0.62f * breathe, 0.5f * breathe, 0.34f, SPIDER_BODY);
            box(b, m, 0f, y + 0.34f, z + 0.02f, 0.44f, 0.34f, 0.28f, SPIDER_BODY);
            box(b, m, 0f, y - 0.22f, z, 0.5f, 0.22f, 0.3f, SPIDER_HAIR);

            // красный узор на брюшке
            box(b, m, 0f, y + 0.04f, z - 0.19f, 0.12f, 0.26f, 0.03f, SPIDER_RED);
            box(b, m, -0.12f, y + 0.16f, z - 0.19f, 0.1f, 0.1f, 0.03f, SPIDER_RED);
            box(b, m, 0.12f, y + 0.16f, z - 0.19f, 0.1f, 0.1f, 0.03f, SPIDER_RED);
            // Small amber jewels and a segmented abdomen instead of a featureless black cube.
            for (int i = -2; i <= 2; i++) {
                box(b, m, i * 0.09f, y - 0.09f, z - 0.185f, 0.055f, 0.12f, 0.035f, ORANGE_LIGHT);
            }

            // глаза
            box(b, m, -0.1f, y + 0.38f, z - 0.14f, 0.06f, 0.06f, 0.03f, SPIDER_RED);
            box(b, m, 0.1f, y + 0.38f, z - 0.14f, 0.06f, 0.06f, 0.03f, SPIDER_RED);

            // 8 лап: по 4 с каждой стороны, с шагом и лёгким покачиванием
            for (int side = -1; side <= 1; side += 2) {
                for (int i = 0; i < 4; i++) {
                    float wave = Mth.sin(anim * 2.6f + i * 1.3f + (side > 0 ? 0.7f : 0f)) * 4f;

                    matrices.pushPose();
                    matrices.translate(0f, y - 0.02f, z);
                    matrices.mulPose(Axis.YP.rotationDegrees(side * (38f + i * 10f)));
                    matrices.mulPose(Axis.ZP.rotationDegrees(side * (-26f - i * 7f) + wave));
                    Matrix4f lm = matrices.last().pose();
                    box(b, lm, side * 0.34f, 0.08f - i * 0.1f, 0f, 0.46f, 0.07f, 0.07f, SPIDER_HAIR);
                    box(b, lm, side * 0.72f, 0.02f - i * 0.14f, 0f, 0.34f, 0.06f, 0.06f, SPIDER_BODY);
                    box(b, lm, side * 0.56f, 0.04f - i * 0.12f, 0f, 0.10f, 0.10f, 0.10f, ORANGE_DARK);
                    matrices.popPose();
                }
            }

            BufferRenderer.drawWithGlobalProgram(b.build());
        } finally {
            end(matrices);
        }
    }

    public static void renderPumpkinBackpack(Player player, float tickDelta, PoseStack matrices, Vec3 cameraPos) {
        if (!canRender(player)) return;
        float anim = (player.tickCount + tickDelta) * 0.12f;
        begin(player, tickDelta, matrices, cameraPos);
        try {
            Matrix4f m = matrices.last().pose();
            BufferBuilder b = beginBuffer();

            float bob = Mth.sin(anim) * 0.02f;
            float z = -0.36f;
            float y = 1.12f + bob;

            Matrix4f pumpkin = new Matrix4f(m).translate(0f, y - 0.24f, z).rotateY((float) Math.PI);
            LowPolyMesh.pumpkin(b, pumpkin, 0.68f, 0.58f, 0.48f);
            // Leather straps and gold buckles visibly connect the backpack to the shoulders.
            for (int side = -1; side <= 1; side += 2) {
                box(b, m, side * 0.22f, 1.35f, -0.19f, 0.065f, 0.53f, 0.045f, WOOD);
                box(b, m, side * 0.22f, 1.13f, -0.22f, 0.10f, 0.09f, 0.035f, LAMP_GLOW);
            }

            // Individually wrapped candy, with solid paper ends.
            float[] candyX = {-0.22f, 0.18f, -0.05f, 0.28f, -0.3f};
            float[] candyY = {-0.34f, -0.3f, -0.42f, -0.2f, -0.18f};
            int[] candyColors = {CANDY_RED, CANDY_BLUE, CANDY_GREEN, CANDY_RED, CANDY_BLUE};
            for (int i = 0; i < candyX.length; i++) {
                box(b, m, candyX[i], y + candyY[i] + Mth.sin(anim + i) * 0.02f, z - 0.02f,
                         0.09f, 0.09f, 0.09f, candyColors[i]);
                box(b, m, candyX[i] - 0.06f, y + candyY[i], z - 0.02f, 0.045f, 0.055f, 0.055f, BONE);
                box(b, m, candyX[i] + 0.06f, y + candyY[i], z - 0.02f, 0.045f, 0.055f, 0.055f, BONE);
            }

            // маленькие крылышки
            for (int side = -1; side <= 1; side += 2) {
                matrices.pushPose();
                matrices.translate(side * 0.36f, y + 0.12f, z + 0.02f);
                matrices.mulPose(Axis.YP.rotationDegrees(side * 34f));
                matrices.mulPose(Axis.ZP.rotationDegrees(side * (18f + Mth.sin(anim * 2f) * 10f)));
                Matrix4f lm = matrices.last().pose();
                for (int feather = 0; feather < 4; feather++) {
                    box(b, lm, side * (0.10f + feather * 0.09f), -feather * 0.035f, 0f,
                            0.11f, 0.24f - feather * 0.025f, 0.055f, feather % 2 == 0 ? BONE : ORANGE_LIGHT);
                }
                matrices.popPose();
            }

            BufferRenderer.drawWithGlobalProgram(b.build());
        } finally {
            end(matrices);
        }
    }

    public static void renderBoneWings(Player player, float tickDelta, PoseStack matrices, Vec3 cameraPos) {
        if (!canRender(player) || player.isFallFlying() || player.getPose() == Pose.SWIMMING || player.isVisuallySwimming()) return;
        float anim = (player.tickCount + tickDelta) * 0.24f;
        float flap = Mth.sin(anim) * 12f;
        begin(player, tickDelta, matrices, cameraPos);
        try {
            for (int side = -1; side <= 1; side += 2) {
                matrices.pushPose();
                matrices.translate(side * 0.12f, 1.32f, -0.18f);
                matrices.mulPose(Axis.YP.rotationDegrees(side * 20f));
                matrices.mulPose(Axis.ZP.rotationDegrees(-side * (3f + flap)));
                matrices.mulPose(Axis.XP.rotationDegrees(8f));

                Matrix4f m = matrices.last().pose();
                BufferBuilder b = beginBuffer();
                // Shoulder, elbow and wrist form an upward arch; fingers fan out into a wing silhouette.
                LowPolyMesh.beam(b, m, 0, 0, 0, side * 0.36f, 0.32f, -0.04f, 0.10f, BONE);
                LowPolyMesh.beam(b, m, side * 0.36f, 0.32f, -0.04f, side * 0.87f, 0.64f, -0.15f, 0.085f, BONE);
                LowPolyMesh.beam(b, m, side * 0.87f, 0.64f, -0.15f, side * 1.33f, 0.51f, -0.24f, 0.065f, BONE);
                box(b, m, side * 0.36f, 0.32f, -0.04f, 0.14f, 0.14f, 0.14f, BONE_DARK);
                box(b, m, side * 0.87f, 0.64f, -0.15f, 0.13f, 0.13f, 0.13f, LAMP_GLOW);
                float[] fingerX = {1.46f, 1.24f, 0.99f, 0.69f, 0.39f};
                float[] fingerY = {0.12f, -0.24f, -0.51f, -0.63f, -0.43f};
                for (int i = 0; i < fingerX.length; i++) {
                    float middleX = side * (0.84f + (fingerX[i] - 0.84f) * 0.63f);
                    float middleY = 0.18f + fingerY[i] * 0.22f;
                    float endX = side * fingerX[i];
                    float endZ = -0.20f - i * 0.015f;
                    LowPolyMesh.beam(b, m, side * 0.87f, 0.59f, -0.15f,
                            middleX, middleY, endZ, 0.055f, BONE_DARK);
                    LowPolyMesh.beam(b, m, middleX, middleY, endZ,
                            endX, fingerY[i], endZ - 0.04f, 0.05f, BONE);
                    box(b, m, middleX, middleY, endZ, 0.075f, 0.075f, 0.075f, BONE);
                    box(b, m, endX, fingerY[i], endZ - 0.04f, 0.06f, 0.09f, 0.06f, LAMP_GLOW);
                }
                BufferRenderer.drawWithGlobalProgram(b.build());
                matrices.popPose();
            }
        } finally {
            end(matrices);
        }
    }

    public static void renderPetDeath(Player player, float tickDelta, PoseStack matrices, Vec3 cameraPos) {
        if (!canRender(player)) return;
        float anim = (player.tickCount + tickDelta) * 0.1f;
        float bob = Mth.sin(anim) * 0.08f;
        begin(player, tickDelta, matrices, cameraPos);
        try {
            Matrix4f m = new Matrix4f(matrices.last().pose()).translate(PetPoses.REAPER_X, 2.05f + bob, 0.02f);
            BufferBuilder b = beginBuffer();
            HalloweenPetModels.reaper(b, m, anim);
            BufferRenderer.drawWithGlobalProgram(b.build());
        } finally {
            end(matrices);
        }
    }

    public static void renderPetZombie(Player player, float tickDelta, PoseStack matrices, Vec3 cameraPos) {
        if (!canRender(player)) return;
        float anim = (player.tickCount + tickDelta) * 0.42f;
        begin(player, tickDelta, matrices, cameraPos);
        try {
            Matrix4f m = new Matrix4f(matrices.last().pose()).translate(PetPoses.ZOMBIE_X, 0.03f + PetPoses.jump(anim), 0.08f);
            BufferBuilder b = beginBuffer();
            HalloweenPetModels.zombie(b, m, anim);
            BufferRenderer.drawWithGlobalProgram(b.build());
        } finally {
            end(matrices);
        }
    }

    // ------------------------------------------------------------------ утилиты

    private static boolean canRender(Player player) {
        return player != null && player.isAlive() && !player.isInvisible();
    }

    private static void begin(Player player, float tickDelta, PoseStack matrices, Vec3 cameraPos) {
        float bodyYaw = Mth.rotLerp(tickDelta, player.yBodyRotO, player.yBodyRot);
        double px = Mth.lerp(tickDelta, player.xo, player.getX()) - cameraPos.x;
        double py = Mth.lerp(tickDelta, player.yo, player.getY()) - cameraPos.y;
        double pz = Mth.lerp(tickDelta, player.zo, player.getZ()) - cameraPos.z;

        matrices.pushPose();
        matrices.translate(px, py, pz);
        matrices.mulPose(Axis.YP.rotationDegrees(-bodyYaw));
        if (player.isShiftKeyDown()) {
            matrices.mulPose(Axis.XP.rotationDegrees(24f));
            matrices.translate(0f, 0.05f, 0.08f);
        }

        RenderSystem.enableBlend();
        RenderSystem.disableCull();
        RenderSystem.enableDepthTest();
        // These are solid models. Disabling depth writes exposes back faces through the body.
        RenderSystem.depthMask(true);
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
    }

    private static void end(PoseStack matrices) {
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
        RenderSystem.depthMask(true);
        matrices.popPose();
    }

    private static BufferBuilder beginBuffer() {
        return Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
    }

    private static void box(BufferBuilder buffer, Matrix4f matrix,
                            float cx, float cy, float cz, float sx, float sy, float sz, int color) {
        float x0 = cx - sx / 2f, x1 = cx + sx / 2f;
        float y0 = cy - sy / 2f, y1 = cy + sy / 2f;
        float z0 = cz - sz / 2f, z1 = cz + sz / 2f;

        int top = shade(color, 1.12f);
        int bottom = shade(color, 0.72f);
        int side = shade(color, 0.9f);
        int front = shade(color, 1.0f);
        int back = shade(color, 0.8f);

        quad(buffer, matrix, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, front);
        quad(buffer, matrix, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, back);
        quad(buffer, matrix, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, side);
        quad(buffer, matrix, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, side);
        quad(buffer, matrix, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, top);
        quad(buffer, matrix, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, bottom);
    }

    private static void quad(BufferBuilder buffer, Matrix4f matrix,
                             float x0, float y0, float z0,
                             float x1, float y1, float z1,
                             float x2, float y2, float z2,
                             float x3, float y3, float z3, int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = (color >>> 24) & 0xFF;
        buffer.addVertex(matrix, x0, y0, z0).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z1).setColor(r, g, b, a);
        buffer.addVertex(matrix, x2, y2, z2).setColor(r, g, b, a);
        buffer.addVertex(matrix, x3, y3, z3).setColor(r, g, b, a);
    }

    private static void quad(BufferBuilder buffer, Matrix4f matrix,
                             float x0, float y0, float x1, float y1, float z, int color) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int a = (color >>> 24) & 0xFF;
        buffer.addVertex(matrix, x0, y0, z).setColor(r, g, b, a);
        buffer.addVertex(matrix, x0, y1, z).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y1, z).setColor(r, g, b, a);
        buffer.addVertex(matrix, x1, y0, z).setColor(r, g, b, a);
    }

    private static int shade(int color, float factor) {
        int r = Math.min(255, (int) (((color >> 16) & 0xFF) * factor));
        int g = Math.min(255, (int) (((color >> 8) & 0xFF) * factor));
        int b = Math.min(255, (int) ((color & 0xFF) * factor));
        return (color & 0xFF000000) | (r << 16) | (g << 8) | b;
    }

    private static int argb(int a, int r, int g, int b) {
        return (a << 24) | (r << 16) | (g << 8) | b;
    }
}
