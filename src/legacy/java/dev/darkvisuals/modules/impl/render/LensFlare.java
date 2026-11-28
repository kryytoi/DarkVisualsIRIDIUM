package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.darkvisuals;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;

public class LensFlare extends Module {

    private static final Identifier GLOW_TEXTURE = darkvisuals.id("hud/glow.png");

    private final NumberSetting intensity =
            new NumberSetting("Интенсивность", 1.0f, 0.2f, 2.5f, 0.1f);
    private final NumberSetting distance =
            new NumberSetting("Дистанция", 80f, 30f, 150f, 5f);
    private final BooleanSetting moonFlare = new BooleanSetting("Луна", true);
    private final BooleanSetting themeColor = new BooleanSetting("Цвет темы", true);

    public LensFlare() {
        super("LensFlare", Category.Render, "Блики линз от солнца и луны");
        getSettings().add(intensity);
        getSettings().add(distance);
        getSettings().add(moonFlare);
        getSettings().add(themeColor);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;

        float skyAngle = getSkyAngle();
        double theta = skyAngle * Math.PI * 2;
        Vec3 sunDir = new Vec3(Math.cos(theta), Math.sin(theta), 0);

        boolean sunUp = sunDir.y > 0.03;
        boolean moonUp = -sunDir.y > 0.03;
        if (!sunUp && (!moonFlare.getValue() || !moonUp)) return;

        Vec3 lightDir = sunUp ? sunDir : sunDir.reverse();
        float strength = intensity.getValue() * (sunUp
                ? Mth.clamp((float) (lightDir.y * 4f), 0.15f, 1f)
                : 0.6f);

        Vec3 camPos = mc.gameRenderer.getMainCamera().position();
        float yawRad = (float) Math.toRadians(-mc.gameRenderer.getMainCamera().yRot());
        float pitchRad = (float) Math.toRadians(mc.gameRenderer.getMainCamera().xRot());
        float cp = Mth.cos(pitchRad);
        Vec3 forward = new Vec3(Math.sin(yawRad) * cp, -Math.sin(pitchRad), Math.cos(yawRad) * cp);

        if (lightDir.dot(forward) < 0.15) return;

        Color accent = ThemeManager.getInstance().getCurrentTheme().getAccentColor();
        Color warm = new Color(255, 220, 160, 255);
        Color cool = new Color(180, 200, 255, 255);
        Color base = sunUp ? warm : cool;
        Color tint = themeColor.getValue() ? accent : base;

        PoseStack matrices = event.getMatrices();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, GLOW_TEXTURE);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        drawFlare(matrices, camPos, lightDir, distance.getValue() * 0.98f, 14f * strength, tint, (int) (150 * strength));

        float[] ghosts = {0.35f, 0.6f, 0.85f, 1.15f, 1.45f, -0.3f};
        float[] sizes = {4f, 7f, 3f, 9f, 5f, 3.5f};
        for (int i = 0; i < ghosts.length; i++) {
            float t = ghosts[i];
            Vec3 ghostDir = lightDir.scale(1f - t).add(forward.scale(t)).normalize();
            if (ghostDir.dot(forward) < 0.2) continue;
            int alpha = (int) ((i % 2 == 0 ? 70 : 45) * strength);
            drawFlare(matrices, camPos, ghostDir, distance.getValue(), sizes[i] * strength, tint, alpha);
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private float getSkyAngle() {
        float timeOfDay = mc.level.getDayTime() % 24000f / 24000f;
        float f = timeOfDay - 0.25f;
        if (f < 0) f++;
        float g = 1.0f - ((Mth.cos(f * (float) Math.PI) + 1.0f) / 2.0f);
        return f + (g - f) / 3.0f;
    }

    private void drawFlare(PoseStack matrices, Vec3 camPos, Vec3 dir, float dist, float size, Color color, int alpha) {
        if (alpha <= 3) return;
        Vec3 pos = camPos.add(dir.scale(dist));

        matrices.pushPose();
        matrices.translate((float) (pos.x - camPos.x), (float) (pos.y - camPos.y), (float) (pos.z - camPos.z));
        matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
        matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

        Matrix4f matrix = matrices.last().pose();
        float half = size / 2f;

        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        buffer.addVertex(matrix, -half, -half, 0).setUv(0, 1).setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
        buffer.addVertex(matrix, -half, half, 0).setUv(0, 0).setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
        buffer.addVertex(matrix, half, half, 0).setUv(1, 0).setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
        buffer.addVertex(matrix, half, -half, 0).setUv(1, 1).setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
        BufferRenderer.drawWithGlobalProgram(buffer.build());

        matrices.popPose();
    }
}
