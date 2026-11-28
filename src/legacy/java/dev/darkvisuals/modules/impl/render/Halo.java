package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;

public class Halo extends Module {

    private final NumberSetting height =
            new NumberSetting("Высота", 2.2f, 0.3f, 6f, 0.1f);
    private final NumberSetting radius =
            new NumberSetting("Радиус", 0.95f, 0.3f, 3f, 0.05f);
    private final NumberSetting thickness =
            new NumberSetting("Толщина", 0.14f, 0.02f, 0.6f, 0.01f);
    private final NumberSetting pulseSpeed =
            new NumberSetting("Скорость пульсации", 1.0f, 0f, 3f, 0.1f);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(255, 235, 170, 255).getRGB());

    public Halo() {
        super("Halo", Category.Render, "Светящийся нимб над головой игрока");
        getSettings().add(height);
        getSettings().add(radius);
        getSettings().add(thickness);
        getSettings().add(pulseSpeed);
        getSettings().add(color);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        float camYaw = mc.gameRenderer.getMainCamera().yRot();
        float camPitch = mc.gameRenderer.getMainCamera().xRot();

        Vec3 player = mc.player.getPosition(event.getTickDelta());
        float eyeHeight = mc.player.getEyeHeight(mc.player.getPose());
        Vec3 pos = player.add(0, eyeHeight + height.getValue(), 0);

        long now = System.currentTimeMillis();
        float pulse = 0.5f + 0.5f * (float) Math.sin(now / 1000.0 * pulseSpeed.getValue() * Math.PI * 2);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        matrices.pushPose();
        matrices.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z));

        matrices.mulPose(Axis.YP.rotationDegrees(-camYaw));
        matrices.mulPose(Axis.XP.rotationDegrees(camPitch));

        drawRing(matrices.last().pose(), radius.getValue(), thickness.getValue(), pulse, 1f);

        drawRing(matrices.last().pose(),
                radius.getValue() * (1f + thickness.getValue() * 0.9f),
                thickness.getValue() * 1.8f, pulse, 0.3f);

        matrices.popPose();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private void drawRing(Matrix4f matrix, float radius, float thickness, float pulse, float intensity) {
        float rIn = radius - thickness * 0.5f * (1f + 0.06f * pulse);
        float rOut = radius + thickness * 0.5f * (1f + 0.06f * pulse);

        Color c = color.getColor();
        int alpha = (int) (c.getAlpha() * intensity * (0.55f + 0.45f * pulse));
        if (alpha <= 4) return;

        int segments = 64;
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (int i = 0; i < segments; i++) {
            double a0 = Math.PI * 2 * i / segments;
            double a1 = Math.PI * 2 * (i + 1) / segments;

            float x0i = (float) (Math.cos(a0) * rIn), y0i = (float) (Math.sin(a0) * rIn);
            float x1i = (float) (Math.cos(a1) * rIn), y1i = (float) (Math.sin(a1) * rIn);
            float x0o = (float) (Math.cos(a0) * rOut), y0o = (float) (Math.sin(a0) * rOut);
            float x1o = (float) (Math.cos(a1) * rOut), y1o = (float) (Math.sin(a1) * rOut);

            buffer.addVertex(matrix, x0i, y0i, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, x1i, y1i, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, x1o, y1o, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, x0o, y0o, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
        }

        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }
}
