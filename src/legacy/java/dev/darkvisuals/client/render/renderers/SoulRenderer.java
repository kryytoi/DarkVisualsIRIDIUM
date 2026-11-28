package dev.darkvisuals.client.render.renderers;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.*;

import static dev.darkvisuals.client.util.Wrapper.mc;

public class SoulRenderer {

    private final ThemeManager themeManager;

    public SoulRenderer(ThemeManager themeManager) {
        this.themeManager = themeManager;
    }

    public void render(EventRender3D.Game e,
                       LivingEntity target,
                       int particleDensity,
                       float ghostsScale,
                       boolean ghostsGlow,
                       double ghostsGlowIntensity,
                       float animationValue,
                       Vec3 fadeOrigin,
                       float lastKnownHeight,
                       float lastKnownWidth,
                       float alphaMultiplier,
                       Color overrideColor) {
        if (target == null && animationValue <= 0) return;

        var camera = mc.gameRenderer.getMainCamera();

        double entX, entY, entZ;
        float iAge;
        float height, radius;

        if (target != null) {
            entX = target.xo + (target.getX() - target.xo) * e.getTickDelta();
            entY = target.yo + (target.getY() - target.yo) * e.getTickDelta();
            entZ = target.zo + (target.getZ() - target.zo) * e.getTickDelta();
            iAge = (float) (target.tickCount - 1 + (target.tickCount - (target.tickCount - 1)) * e.getTickDelta());
            height = target.getBbHeight();
            radius = target.getBbWidth();
        } else if (fadeOrigin != null) {

            entX = fadeOrigin.x;
            entY = fadeOrigin.y;
            entZ = fadeOrigin.z;
            iAge = 0;
            height = lastKnownHeight;
            radius = lastKnownWidth;
        } else {
            return;
        }

        double tPosX = entX - camera.position().x;
        double tPosY = entY - camera.position().y;
        double tPosZ = entZ - camera.position().z;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, darkvisuals.id("hud/bloom.png"));
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        if (mc.player != null && target != null && mc.player.hasLineOfSight(target)) {
            RenderSystem.enableDepthTest();
            RenderSystem.depthMask(false);
        } else {
            RenderSystem.disableDepthTest();
        }

        float ageMultiplier = iAge * 2.5f;
        Color themeColor = overrideColor != null ? overrideColor : themeManager.getThemeColor();
        float scale = ghostsScale;

        PoseStack base = e.getMatrices();
        base.pushPose();

        if (target != null) {
            base.translate(tPosX, tPosY + height * 0.5, tPosZ);
        } else {
            base.translate(tPosX, tPosY, tPosZ);
        }

        if (ghostsGlow) {
            float glowScale = scale * (1.0f + (float) ghostsGlowIntensity);
            for (int j = 0; j < 3; j++) {
                float jOffset = j * 120;
                for (int i = 0; i <= particleDensity; i++) {
                    float iFloat = (float) i;

                    float particleProgress = iFloat / (float) particleDensity;
                    float fadeMultiplier = Math.min(1.0f, Math.max(0.0f, animationValue - particleProgress));
                    if (fadeMultiplier <= 0) continue;

                    double radians = Math.toRadians(((iFloat / 1.5f + iAge) * 8 + jOffset) % 2880);
                    double sinQuad = Math.sin(Math.toRadians(ageMultiplier + i * (j + 1)) * 3f) / 1.8f;

                    int glowAlpha = clamp255(180 * ghostsGlowIntensity * fadeMultiplier * alphaMultiplier);
                    Color glowColor = new Color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(), glowAlpha);

                    double offsetX = Math.cos(radians) * radius;
                    double offsetY = sinQuad;
                    double offsetZ = Math.sin(radians) * radius;

                    base.pushPose();
                    base.translate(offsetX, offsetY, offsetZ);
                    base.mulPose(camera.rotation());

                    Matrix4f matrix = base.last().pose();
                    BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                    buffer.addVertex(matrix, -glowScale, glowScale, 0).setUv(0f, 1f).setColor(glowColor.getRGB());
                    buffer.addVertex(matrix, glowScale, glowScale, 0).setUv(1f, 1f).setColor(glowColor.getRGB());
                    buffer.addVertex(matrix, glowScale, -glowScale, 0).setUv(1f, 0).setColor(glowColor.getRGB());
                    buffer.addVertex(matrix, -glowScale, -glowScale, 0).setUv(0, 0).setColor(glowColor.getRGB());
                    BufferRenderer.drawWithGlobalProgram(buffer.build());

                    base.popPose();
                }
            }
        }

        for (int j = 0; j < 3; j++) {
            float jOffset = j * 120;
            float jMultiplier = j + 1;

            for (int i = 0; i <= particleDensity; i++) {
                float iFloat = (float) i;

                float particleProgress = iFloat / (float) particleDensity;
                float fadeMultiplier = Math.min(1.0f, Math.max(0.0f, animationValue - particleProgress));
                if (fadeMultiplier <= 0) continue;

                double radians = Math.toRadians(((iFloat / 1.5f + iAge) * 8 + jOffset) % 2880);
                double sinQuad = Math.sin(Math.toRadians(ageMultiplier + i * jMultiplier) * 3f) / 1.8f;

                float baseAlpha = Math.min(1f, Math.max(0.3f, iFloat / (float) particleDensity));
                int color = new Color(themeColor.getRed(), themeColor.getGreen(), themeColor.getBlue(), clamp255(200 * baseAlpha * fadeMultiplier * alphaMultiplier)).getRGB();

                double offsetX = Math.cos(radians) * radius;
                double offsetY = sinQuad;
                double offsetZ = Math.sin(radians) * radius;

                base.pushPose();
                base.translate(offsetX, offsetY, offsetZ);
                base.mulPose(camera.rotation());

                Matrix4f matrix = base.last().pose();
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                buffer.addVertex(matrix, -scale, scale, 0).setUv(0f, 1f).setColor(color);
                buffer.addVertex(matrix, scale, scale, 0).setUv(1f, 1f).setColor(color);
                buffer.addVertex(matrix, scale, -scale, 0).setUv(1f, 0).setColor(color);
                buffer.addVertex(matrix, -scale, -scale, 0).setUv(0, 0).setColor(color);
                BufferRenderer.drawWithGlobalProgram(buffer.build());

                base.popPose();
            }
        }

        base.popPose();

        if (mc.player != null && target != null && mc.player.hasLineOfSight(target)) {
            RenderSystem.depthMask(true);
        }
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }

    private static int clamp255(double v) {
        if (v < 0) return 0;
        if (v > 255) return 255;
        return (int) Math.round(v);
    }
}

