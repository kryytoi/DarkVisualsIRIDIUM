package dev.darkvisuals.client.render.renderers;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.awt.*;

import static dev.darkvisuals.client.util.Wrapper.mc;

public class JelloRenderer {

    private final ThemeManager themeManager;

    public JelloRenderer(ThemeManager themeManager) {
        this.themeManager = themeManager;
    }

    public void render(EventRender3D.Game e,
                       LivingEntity target,
                       Vec3 fadeOrigin,
                       float lastKnownWidth,
                       float lastKnownHeight,
                       double jelloHeight,
                       double jelloAnimationSpeed,
                       boolean jelloGlow,
                       double jelloGlowIntensity,
                       float animationValue,
                       Color overrideColor) {
        if (target == null && fadeOrigin == null) return;
        if (animationValue <= 0) return;

        Vec3 centerWorld = target != null ? target.getPosition(e.getTickDelta()).add(0, target.getBbHeight() * 0.5, 0) : fadeOrigin;
        var camera = mc.gameRenderer.getMainCamera();

        double tPosX = centerWorld.x - camera.position().x;
        double tPosY = centerWorld.y - camera.position().y - (target != null ? target.getBbHeight() : lastKnownHeight) * 0.5;
        double tPosZ = centerWorld.z - camera.position().z;

        float height = (float) jelloHeight * animationValue;

        double duration = jelloAnimationSpeed;
        double elapsed = (System.currentTimeMillis() % duration);
        boolean side = elapsed > duration / 2.0;
        double progress = elapsed / (duration / 2.0);
        if (side) {
            --progress;
        } else {
            progress = 1 - progress;
        }
        progress = progress < 0.5 ? 2.0 * progress * progress : 1.0 - Math.pow(-2.0 * progress + 2.0, 2.0) / 2.0;
        double eased = (double) (height / 1.5F) * (progress > 0.5 ? 1.0 - progress : progress) * (double) (side ? -1 : 1) * animationValue;

        PoseStack matrices = e.getMatrices();
        matrices.pushPose();
        matrices.translate(tPosX, tPosY, tPosZ);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableCull();

        if (mc.player != null && target != null && mc.player.hasLineOfSight(target)) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
        } else {
            RenderSystem.disableDepthTest();
        }

        GL11.glEnable(GL11.GL_LINE_SMOOTH);
        GL11.glHint(GL11.GL_LINE_SMOOTH_HINT, GL11.GL_NICEST);

        Color themeColor = overrideColor != null ? overrideColor : themeManager.getThemeColor();

        int baseBloomColor = new Color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(), clamp255(255 * (jelloGlow ? jelloGlowIntensity : 1.0f))).getRGB();
        int baseCoreColor = new Color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(), clamp255(1)).getRGB();

        Matrix4f matrix = matrices.last().pose();
        int segments = 360;

        float radius = lastKnownWidth * animationValue;

        int trailLayers = 6;

        for (int layer = 0; layer < trailLayers; layer++) {

            float layerAlpha = Math.max(0.0f, 1.0f - (layer * 0.2f));

            RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);

            for (int i = 0; i <= segments; ++i) {
                double angle = Math.toRadians(i);
                float x = (float) (Math.cos(angle) * radius);
                float z = (float) (Math.sin(angle) * radius);

                int finalCoreColor = applyAlphaToColor(baseCoreColor, layerAlpha);
                int finalBloomColor = applyAlphaToColor(baseBloomColor, layerAlpha);

                buffer.addVertex(matrix, x, (float) ((height * progress + eased)), z).setColor(finalCoreColor);
                buffer.addVertex(matrix, x, (float) ((height * progress)), z).setColor(finalBloomColor);
            }
            BufferRenderer.drawWithGlobalProgram(buffer.build());
        }

        GL11.glDisable(GL11.GL_LINE_SMOOTH);
        RenderSystem.enableCull();
        if (mc.player != null && target != null && mc.player.hasLineOfSight(target)) {
            RenderSystem.depthMask(true);
        }
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1f, 1f, 1f, 1f);

        matrices.popPose();
    }

    private static int clamp255(double v) {
        if (v < 0) return 0;
        if (v > 255) return 255;
        return (int) Math.round(v);
    }

    private static int applyAlphaToColor(int color, float alpha) {
        int r = (color >> 16) & 0xFF;
        int g = (color >> 8) & 0xFF;
        int b = color & 0xFF;
        int existingAlpha = (color >> 24) & 0xFF;
        int newAlpha = clamp255(existingAlpha * alpha);
        return (newAlpha << 24) | (r << 16) | (g << 8) | b;
    }
}
