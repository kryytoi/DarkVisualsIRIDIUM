package dev.darkvisuals.modules.impl.render.lyrics;

import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.darkvisuals.client.render.builders.Builder;
import dev.darkvisuals.client.render.msdf.MsdfFont;
import dev.darkvisuals.client.render.renderers.impl.BuiltText;
import org.joml.Matrix4f;

import java.awt.Color;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public class LyricParticle3D {
    private final String text;
    private final Vec3 basePosition;
    private final long startTimeMs;
    private final long durationMs;
    private final float floatHeight;
    private final float tiltSign;
    private boolean forceExpire = false;

    public LyricParticle3D(String text, Vec3 basePosition, long startTimeMs, long durationMs, float floatHeight) {
        this.text = text;
        this.basePosition = basePosition;
        this.startTimeMs = startTimeMs;
        this.durationMs = durationMs;
        this.floatHeight = floatHeight;
        this.tiltSign = Math.random() > 0.5 ? 1.0f : -1.0f;
    }

    public Vec3 getBasePosition() {
        return basePosition;
    }

    public void dismiss() {
        this.forceExpire = true;
    }

    public boolean isDead(long audioTimeMs) {
        return forceExpire || (audioTimeMs - startTimeMs >= durationMs);
    }

    public String getText() {
        return text;
    }

    public void render(PoseStack matrices, Camera camera, MsdfFont font, String animMode, int colorRgb, long audioTimeMs, boolean ignoreDepth) {
        long elapsed = audioTimeMs - startTimeMs;
        if (elapsed < 0 || elapsed >= durationMs || forceExpire) return;

        float progress = Mth.clamp((float) elapsed / (float) durationMs, 0.0f, 1.0f);

        float alpha = 1.0f;
        double offsetY = 0.0;
        float animScale = 1.0f;
        float rotationTilt = 0.0f;
        String displayText = this.text;

        switch (animMode) {
            case "Typewriter" -> {
                if (progress < 0.30f) {
                    float typeProgress = progress / 0.30f;
                    int visibleChars = Math.min(this.text.length(), (int) Math.ceil(this.text.length() * typeProgress));
                    displayText = this.text.substring(0, Math.max(1, visibleChars));
                    alpha = Math.min(1.0f, progress / 0.08f);
                    offsetY = progress * (floatHeight * 0.2);
                } else if (progress < 0.75f) {
                    displayText = this.text;
                    alpha = 1.0f;
                    offsetY = progress * (floatHeight * 0.2);
                } else {
                    float eraseProgress = (progress - 0.75f) / 0.25f;
                    int remainingChars = Math.max(0, this.text.length() - (int) Math.floor(this.text.length() * eraseProgress));
                    displayText = this.text.substring(0, remainingChars);
                    alpha = 1.0f - (eraseProgress * 0.7f);
                    offsetY = progress * (floatHeight * 0.2);
                }
            }
            case "PopScale" -> {
                if (progress < 0.18f) {
                    float t = progress / 0.18f;
                    alpha = easeOutCubic(t);
                    animScale = 0.35f + 0.65f * easeOutBack(t);
                    offsetY = -0.04 * (1.0f - easeOutCubic(t));
                } else if (progress < 0.80f) {
                    alpha = 1.0f;
                    animScale = 1.0f;
                    offsetY = 0.0;
                } else {
                    float t = (progress - 0.80f) / 0.20f;
                    alpha = 1.0f - easeInCubic(t);
                    animScale = 1.0f - 0.05f * t;
                    offsetY = 0.03 * easeInCubic(t);
                }
            }
            case "KineticSlide" -> {
                if (progress < 0.20f) {
                    float t = progress / 0.20f;
                    alpha = easeOutCubic(t);
                    offsetY = -0.15 * (1.0f - easeOutCubic(t));
                    animScale = 0.92f + 0.08f * t;
                    rotationTilt = (1.0f - t) * 4.0f * tiltSign;
                } else if (progress < 0.80f) {
                    alpha = 1.0f;
                    offsetY = 0.0;
                    animScale = 1.0f;
                    rotationTilt = 0.0f;
                } else {
                    float t = (progress - 0.80f) / 0.20f;
                    alpha = 1.0f - easeInCubic(t);
                    offsetY = 0.05 * easeInCubic(t);
                    animScale = 1.0f - 0.04f * t;
                }
            }
            case "Fade" -> {
                if (progress < 0.15f) {
                    alpha = progress / 0.15f;
                } else if (progress < 0.80f) {
                    alpha = 1.0f;
                } else {
                    alpha = 1.0f - ((progress - 0.80f) / 0.20f);
                }
            }
            default -> {
                if (progress < 0.15f) {
                    float t = progress / 0.15f;
                    alpha = easeOutCubic(t);
                    offsetY = -0.06 * (1.0f - easeOutCubic(t));
                    animScale = 0.93f + 0.07f * easeOutBack(t);
                } else if (progress < 0.80f) {
                    alpha = 1.0f;
                    offsetY = 0.0;
                    animScale = 1.0f;
                } else {
                    float t = (progress - 0.80f) / 0.20f;
                    alpha = 1.0f - easeInCubic(t);
                    offsetY = 0.04 * easeInCubic(t);
                    animScale = 1.0f - 0.03f * t;
                }
            }
        }

        alpha = Mth.clamp(alpha, 0.0f, 1.0f);
        if (alpha <= 0.001f || displayText == null || displayText.isBlank()) return;

        Vec3 camPos = camera.position();
        double renderX = basePosition.x - camPos.x;
        double renderY = (basePosition.y + offsetY) - camPos.y;
        double renderZ = basePosition.z - camPos.z;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();
        if (ignoreDepth) {
            RenderSystem.disableDepthTest();
        } else {
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
        }
        RenderSystem.depthMask(false);

        matrices.pushPose();
        try {
            matrices.translate(renderX, renderY, renderZ);
            matrices.mulPose(camera.rotation());

            if (rotationTilt != 0.0f) {
                matrices.mulPose(Axis.ZP.rotationDegrees(rotationTilt));
            }

            float fontSize = 24.0f;
            float textWidth = font.getWidth(displayText, fontSize);
            float staticScale = Math.min(0.02f, 2.6f / Math.max(1f, textWidth)) * animScale;
            matrices.scale(staticScale, -staticScale, staticScale);
            float xOffset = -textWidth / 2.0f;
            float yOffset = -fontSize * 0.35f;

            int alphaInt = (int) (alpha * 255.0f);
            Color finalColor = new Color((colorRgb >> 16) & 0xFF, (colorRgb >> 8) & 0xFF, colorRgb & 0xFF, alphaInt);
            Matrix4f modelMatrix = matrices.last().pose();
            BuiltText built = Builder.text()
                    .font(font)
                    .text(displayText)
                    .size(fontSize)
                    .thickness(0.05f)
                    .color(finalColor)
                    .build();
            built.render(modelMatrix, xOffset, yOffset, 0.0f);
        } finally {
            matrices.popPose();
            RenderSystem.depthMask(true);
            RenderSystem.enableDepthTest();
            RenderSystem.depthFunc(515);
            RenderSystem.enableCull();
        }
    }

    private static float easeOutCubic(float t) {
        return 1.0f - (float) Math.pow(1.0f - t, 3);
    }

    private static float easeInCubic(float t) {
        return (float) Math.pow(t, 3);
    }

    private static float easeOutBack(float t) {
        float c1 = 1.70158f;
        float c3 = c1 + 1.0f;
        return 1.0f + c3 * (float) Math.pow(t - 1.0f, 3) + c1 * (float) Math.pow(t - 1.0f, 2);
    }
}
