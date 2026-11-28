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
import dev.darkvisuals.modules.settings.impl.ColorSetting;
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

public class PlayerAura extends Module {

    private static final Identifier GLOW_TEXTURE = darkvisuals.id("hud/glow.png");
    private static final int RING_SEGMENTS = 64;

    private final NumberSetting ringRadius =
            new NumberSetting("Радиус колец", 1.1f, 0.5f, 3.0f, 0.1f);
    private final NumberSetting speed =
            new NumberSetting("Скорость вращения", 1.0f, 0.1f, 4.0f, 0.1f);
    private final NumberSetting orbCount =
            new NumberSetting("Кол-во орбов", 3f, 0f, 8f, 1f);
    private final BooleanSetting secondRing = new BooleanSetting("Второе кольцо", true);
    private final BooleanSetting themeColor = new BooleanSetting("Цвет темы", true);
    private final ColorSetting auraColor =
            new ColorSetting("Цвет ауры", new Color(140, 100, 255, 255).getRGB());

    public PlayerAura() {
        super("PlayerAura", Category.Render, "Вращающиеся кольца и орбы вокруг игрока");
        getSettings().add(ringRadius);
        getSettings().add(speed);
        getSettings().add(orbCount);
        getSettings().add(secondRing);
        getSettings().add(themeColor);
        getSettings().add(auraColor);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        float time = now / 1000f;

        Vec3 playerPos = mc.player.getPosition(event.getTickDelta());
        float ringR = ringRadius.getValue();
        float rot = time * 40f * speed.getValue();

        Color color = themeColor.getValue()
                ? ThemeManager.getInstance().getCurrentTheme().getAccentColor()
                : auraColor.getColor();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        matrices.pushPose();
        matrices.translate(
                (float) (playerPos.x - cam.x),
                (float) (playerPos.y - cam.y + 0.15),
                (float) (playerPos.z - cam.z));

        drawAuraRing(matrices, ringR, rot, color, 1.0f);
        if (secondRing.getValue()) {
            drawAuraRing(matrices, ringR * 0.72f, -rot * 1.4f, color, 0.7f);
        }
        matrices.popPose();

        int orbs = (int) (float) orbCount.getValue();
        if (orbs > 0) {
            RenderSystem.setShaderTexture(0, GLOW_TEXTURE);
            RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);
            for (int i = 0; i < orbs; i++) {
                float angle = time * 1.6f * speed.getValue() + i * (Mth.TWO_PI / orbs);
                float wobble = Mth.sin(time * 2.2f + i * 2.1f);
                Vec3 orbPos = playerPos.add(
                        Math.cos(angle) * ringR * 1.05f,
                        1.0 + wobble * 0.35,
                        Math.sin(angle) * ringR * 1.05f);

                matrices.pushPose();
                matrices.translate((float) (orbPos.x - cam.x), (float) (orbPos.y - cam.y), (float) (orbPos.z - cam.z));
                matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
                matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

                Matrix4f matrix = matrices.last().pose();
                float half = 0.22f;
                int alpha = (int) (170 + 60 * wobble);
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
                buffer.addVertex(matrix, -half, -half, 0).setUv(0, 1).setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
                buffer.addVertex(matrix, -half, half, 0).setUv(0, 0).setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
                buffer.addVertex(matrix, half, half, 0).setUv(1, 0).setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
                buffer.addVertex(matrix, half, -half, 0).setUv(1, 1).setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
                BufferRenderer.drawWithGlobalProgram(buffer.build());
                matrices.popPose();
            }
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private void drawAuraRing(PoseStack matrices, float radius, float rotation, Color color, float strength) {
        Matrix4f matrix = matrices.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(
                VertexFormat.Mode.TRIANGLE_STRIP, DefaultVertexFormat.POSITION_COLOR);

        for (int i = 0; i <= RING_SEGMENTS; i++) {
            float angle = (float) (i * (Math.PI * 2.0) / RING_SEGMENTS);
            float cos = Mth.cos(angle);
            float sin = Mth.sin(angle);

            float wave = 0.45f + 0.55f * (0.5f + 0.5f * Mth.sin(angle * 3f + (float) Math.toRadians(rotation)));
            int alpha = (int) (170 * wave * strength);
            int innerAlpha = (int) (60 * wave * strength);

            buffer.addVertex(matrix, cos * radius * 0.55f, 0, sin * radius * 0.55f)
                    .setColor(color.getRed(), color.getGreen(), color.getBlue(), innerAlpha);
            buffer.addVertex(matrix, cos * radius, 0, sin * radius)
                    .setColor(color.getRed(), color.getGreen(), color.getBlue(), alpha);
        }
        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }
}
