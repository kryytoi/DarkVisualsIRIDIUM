package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.events.impl.EventTick;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.Iterator;

public class ElytraTrails extends Module {

    private final NumberSetting length =
            new NumberSetting("Длина", 45f, 10f, 120f, 5f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.3f, 0.08f, 1.0f, 0.02f);
    private final NumberSetting brightness =
            new NumberSetting("Яркость", 200f, 40f, 255f, 10f);
    private final BooleanSetting rainbow = new BooleanSetting("Радуга", true);
    private final ColorSetting trailColor =
            new ColorSetting("Цвет", new Color(170, 130, 255, 255).getRGB());

    private final ArrayDeque<Vec3> leftTrail = new ArrayDeque<>();
    private final ArrayDeque<Vec3> rightTrail = new ArrayDeque<>();

    public ElytraTrails() {
        super("ElytraTrails", Category.Render, "Шлейф от крыльев при полёте");
        getSettings().add(length);
        getSettings().add(size);
        getSettings().add(brightness);
        getSettings().add(rainbow);
        getSettings().add(trailColor);
    }

    @Override
    public void onDisable() {
        leftTrail.clear();
        rightTrail.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        int maxPoints = (int) (float) length.getValue();

        if (mc.player.isFallFlying()) {

            float yawRad = (float) Math.toRadians(mc.player.getYRot());
            double wingSpan = 0.62;
            double back = 0.35;
            double wingY = mc.player.getY() + 1.05;

            double bx = mc.player.getX() - Math.sin(yawRad) * back;
            double bz = mc.player.getZ() + Math.cos(yawRad) * back;

            Vec3 left = new Vec3(
                    bx + Math.cos(yawRad) * -wingSpan, wingY, bz - Math.sin(yawRad) * -wingSpan);
            Vec3 right = new Vec3(
                    bx + Math.cos(yawRad) * wingSpan, wingY, bz - Math.sin(yawRad) * wingSpan);

            leftTrail.addLast(left);
            rightTrail.addLast(right);
        } else {

            if (!leftTrail.isEmpty()) leftTrail.pollFirst();
            if (!rightTrail.isEmpty()) rightTrail.pollFirst();
        }

        while (leftTrail.size() > maxPoints) leftTrail.pollFirst();
        while (rightTrail.size() > maxPoints) rightTrail.pollFirst();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (leftTrail.isEmpty() && rightTrail.isEmpty()) return;
        if (fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        float camYaw = mc.gameRenderer.getMainCamera().yRot();
        float camPitch = mc.gameRenderer.getMainCamera().xRot();
        long now = System.currentTimeMillis();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        renderTrail(matrices, leftTrail, cam, camYaw, camPitch, now);
        renderTrail(matrices, rightTrail, cam, camYaw, camPitch, now);

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private void renderTrail(PoseStack matrices, ArrayDeque<Vec3> trail,
                             Vec3 cam, float camYaw, float camPitch, long now) {
        int count = trail.size();
        if (count < 2) return;

        float maxAlpha = brightness.getValue();
        Color base = rainbow.getValue() ? null : trailColor.getColor();
        float maxSize = size.getValue();

        int idx = 0;
        for (Iterator<Vec3> it = trail.descendingIterator(); it.hasNext(); ) {
            Vec3 point = it.next();

            float t = (float) idx / (float) (count - 1);
            idx++;

            float fade = (1f - t);
            float pointSize = maxSize * (0.4f + 0.6f * fade);
            int alpha = (int) (maxAlpha * fade * fade);
            if (alpha <= 4) continue;

            Color c;
            if (base != null) {
                c = new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);
            } else {
                int rgb = Color.HSBtoRGB((now / 7000f + t * 0.3f) % 1f, 0.7f, 1f);
                c = new Color((rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF, alpha);
            }

            matrices.pushPose();
            matrices.translate((float) (point.x - cam.x), (float) (point.y - cam.y), (float) (point.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-camYaw));
            matrices.mulPose(Axis.XP.rotationDegrees(camPitch));

            Matrix4f matrix = matrices.last().pose();
            float half = pointSize;
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setColor(c.getRGB());
            buffer.addVertex(matrix, half, -half, 0).setColor(c.getRGB());
            buffer.addVertex(matrix, half, half, 0).setColor(c.getRGB());
            buffer.addVertex(matrix, -half, half, 0).setColor(c.getRGB());
            BufferRenderer.drawWithGlobalProgram(buffer.build());

            matrices.popPose();
        }
    }
}
