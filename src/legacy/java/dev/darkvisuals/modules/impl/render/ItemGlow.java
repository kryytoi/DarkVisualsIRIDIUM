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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;

public class ItemGlow extends Module {

    private static final Identifier GLOW_TEXTURE = darkvisuals.id("hud/glow.png");

    private final NumberSetting range =
            new NumberSetting("Дистанция", 24f, 4f, 64f, 1f);
    private final NumberSetting size =
            new NumberSetting("Размер свечения", 0.8f, 0.3f, 2.0f, 0.1f);
    private final BooleanSetting xpOrbs = new BooleanSetting("XP сферы", true);
    private final BooleanSetting pulse = new BooleanSetting("Пульсация", true);
    private final ColorSetting itemColor =
            new ColorSetting("Цвет предметов", new Color(255, 230, 150, 255).getRGB());
    private final ColorSetting orbColor =
            new ColorSetting("Цвет XP сфер", new Color(120, 255, 140, 255).getRGB());

    public ItemGlow() {
        super("ItemGlow", Category.Render, "Мягкое свечение вокруг выпавших предметов и XP сфер");
        getSettings().add(range);
        getSettings().add(size);
        getSettings().add(xpOrbs);
        getSettings().add(pulse);
        getSettings().add(itemColor);
        getSettings().add(orbColor);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        float maxRange = range.getValue();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, GLOW_TEXTURE);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        for (Entity entity : mc.level.entitiesForRendering()) {
            boolean isItem = entity instanceof ItemEntity;
            boolean isOrb = entity instanceof ExperienceOrb;
            if (!isItem && !(isOrb && xpOrbs.getValue())) continue;

            double dist = entity.position().distanceTo(mc.player.position());
            if (dist > maxRange) continue;

            float distFade = Mth.clamp((float) ((maxRange - dist) / 4f), 0f, 1f);

            float ageFade = Mth.clamp(entity.tickCount / 8f, 0f, 1f);
            float pulseMod = pulse.getValue()
                    ? 0.8f + 0.2f * Mth.sin(now / 350f + entity.getId() * 1.7f)
                    : 1f;

            Color c = isOrb ? orbColor.getColor() : itemColor.getColor();
            int alpha = (int) (120 * distFade * ageFade * pulseMod);
            if (alpha <= 3) continue;

            Vec3 pos = entity.getPosition(event.getTickDelta());
            float glowSize = size.getValue() * (isOrb ? 0.7f : 1f)
                    * (pulse.getValue() ? 0.9f + 0.1f * Mth.sin(now / 350f + entity.getId() * 1.7f) : 1f);

            matrices.pushPose();
            matrices.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f matrix = matrices.last().pose();
            float half = glowSize / 2f;

            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setUv(0, 1).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, -half, half, 0).setUv(0, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, half, half, 0).setUv(1, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, half, -half, 0).setUv(1, 1).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            BufferRenderer.drawWithGlobalProgram(buffer.build());

            matrices.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
