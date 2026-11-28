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
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class TorchGlow extends Module {

    private static final Identifier GLOW_TEXTURE = darkvisuals.id("hud/glow.png");

    private final NumberSetting radius =
            new NumberSetting("Радиус поиска", 7f, 3f, 12f, 1f);
    private final NumberSetting glowSize =
            new NumberSetting("Размер свечения", 0.55f, 0.2f, 1.5f, 0.05f);
    private final NumberSetting minLight =
            new NumberSetting("Мин. светимость", 10f, 1f, 15f, 1f);
    private final BooleanSetting sparks = new BooleanSetting("Искры", true);
    private final ColorSetting glowColor =
            new ColorSetting("Цвет свечения", new Color(255, 170, 80, 255).getRGB());

    private static final class Ember {
        Vec3 pos;
        final long birth;
        final float size;
        final float phase;

        Ember(Vec3 pos, float size, float phase) {
            this.pos = pos;
            this.birth = System.currentTimeMillis();
            this.size = size;
            this.phase = phase;
        }
    }

    private final List<BlockPos> lightSources = new ArrayList<>();
    private final List<Ember> embers = new ArrayList<>();
    private final Random rnd = new Random();
    private int scanCooldown = 0;

    public TorchGlow() {
        super("TorchGlow", Category.Render, "Свечение факелов и светящихся блоков");
        getSettings().add(radius);
        getSettings().add(glowSize);
        getSettings().add(minLight);
        getSettings().add(sparks);
        getSettings().add(glowColor);
    }

    @Override
    public void onDisable() {
        lightSources.clear();
        embers.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        if (--scanCooldown <= 0) {
            scanCooldown = 20;
            lightSources.clear();
            int r = (int) (float) radius.getValue();
            int minLum = (int) (float) minLight.getValue();
            BlockPos center = mc.player.blockPosition();
            for (BlockPos pos : BlockPos.withinManhattan(center, r, r / 2 + 2, r)) {
                if (mc.level.getBlockState(pos).getLightEmission() >= minLum) {
                    lightSources.add(pos.immutable());
                }
            }
        }

        long now = System.currentTimeMillis();
        Iterator<Ember> it = embers.iterator();
        while (it.hasNext()) {
            Ember ember = it.next();
            if (now - ember.birth >= 1400L) {
                it.remove();
                continue;
            }
            double t = (now - ember.birth) / 200.0;
            ember.pos = ember.pos.add(
                    Math.sin(t * 0.8 + ember.phase) * 0.006,
                    0.012 + Math.sin(t + ember.phase) * 0.004,
                    Math.cos(t * 0.7 + ember.phase) * 0.006);
        }

        if (sparks.getValue() && !lightSources.isEmpty() && mc.player.tickCount % 3 == 0) {
            BlockPos pos = lightSources.get(rnd.nextInt(lightSources.size()));
            if (rnd.nextFloat() < 0.35f) {
                embers.add(new Ember(
                        Vec3.atLowerCornerOf(pos).add(0.5 + (rnd.nextDouble() - 0.5) * 0.3, 0.4, 0.5 + (rnd.nextDouble() - 0.5) * 0.3),
                        0.4f + rnd.nextFloat() * 0.7f,
                        rnd.nextFloat() * (float) (Math.PI * 2)));
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (lightSources.isEmpty() && embers.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        Color c = glowColor.getColor();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, GLOW_TEXTURE);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        for (BlockPos pos : lightSources) {
            double dist = Vec3.atCenterOf(pos).distanceTo(mc.player.position());
            float distFade = Mth.clamp((float) ((radius.getValue() * 1.4 - dist) / 4f), 0f, 1f);
            float flicker = 0.82f + 0.18f * Mth.sin(now / 260f + (pos.getX() * 31 + pos.getZ() * 17) % 10);
            int alpha = (int) (95 * distFade * flicker);
            if (alpha <= 3) continue;

            float half = glowSize.getValue();

            matrices.pushPose();
            matrices.translate((float) (pos.getX() + 0.5 - cam.x), (float) (pos.getY() + 0.55 - cam.y), (float) (pos.getZ() + 0.5 - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f matrix = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setUv(0, 1).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha / 2);
            buffer.addVertex(matrix, -half, half, 0).setUv(0, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha / 2);
            buffer.addVertex(matrix, half, half, 0).setUv(1, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, half, -half, 0).setUv(1, 1).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha / 2);
            BufferRenderer.drawWithGlobalProgram(buffer.build());

            matrices.popPose();
        }

        for (Ember ember : embers) {
            float lifeT = (now - ember.birth) / 1400f;
            float fadeIn = Mth.clamp(lifeT / 0.15f, 0f, 1f);
            float fadeOut = Mth.clamp((1f - lifeT) / 0.3f, 0f, 1f);
            int alpha = (int) (200 * fadeIn * fadeOut);
            if (alpha <= 3) continue;

            float half = 0.035f * ember.size;

            matrices.pushPose();
            matrices.translate((float) (ember.pos.x - cam.x), (float) (ember.pos.y - cam.y), (float) (ember.pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f matrix = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setUv(0, 1).setColor(c.getRed(), c.getGreen(), c.getBlue(), 0);
            buffer.addVertex(matrix, -half, half, 0).setUv(0, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha / 2);
            buffer.addVertex(matrix, half, half, 0).setUv(1, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, half, -half, 0).setUv(1, 1).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha / 2);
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
