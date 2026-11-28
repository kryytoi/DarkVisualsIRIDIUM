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
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;

public class ArrowTrails extends Module {

    private final NumberSetting length =
            new NumberSetting("Длина следа", 22f, 6f, 60f, 1f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.12f, 0.03f, 0.4f, 0.01f);
    private final NumberSetting range =
            new NumberSetting("Дистанция", 48f, 8f, 96f, 1f);
    private final BooleanSetting rainbow = new BooleanSetting("Радуга", true);
    private final ColorSetting trailColor =
            new ColorSetting("Цвет", new Color(140, 220, 255, 255).getRGB());

    private final Map<Entity, ArrayDeque<Vec3>> trails = new HashMap<>();

    public ArrowTrails() {
        super("ArrowTrails", Category.Render, "Светящийся след за летящими стрелами");
        getSettings().add(length);
        getSettings().add(size);
        getSettings().add(range);
        getSettings().add(rainbow);
        getSettings().add(trailColor);
    }

    @Override
    public void onDisable() {
        trails.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        int maxPoints = (int) (float) length.getValue();

        trails.keySet().removeIf(e -> e.isRemoved() || e.tickCount > 600
                || e.position().distanceTo(mc.player.position()) > range.getValue() * 1.5);

        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof AbstractArrow)) continue;
            if (entity.position().distanceTo(mc.player.position()) > range.getValue()) continue;

            if (entity.getDeltaMovement().lengthSqr() < 0.04) continue;

            ArrayDeque<Vec3> trail = trails.computeIfAbsent(entity, k -> new ArrayDeque<>());
            Vec3 pos = entity.position();
            Vec3 last = trail.peekLast();
            if (last == null || last.distanceToSqr(pos) > 0.02) {
                trail.addLast(pos);
            }
            while (trail.size() > maxPoints) trail.pollFirst();
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (trails.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        Color base = trailColor.getColor();
        float maxRange = range.getValue();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (ArrayDeque<Vec3> trail : trails.values()) {
            if (trail.isEmpty()) continue;

            int count = trail.size();
            int idx = 0;
            for (Vec3 point : trail) {

                float t = count <= 1 ? 1f : (float) idx / (float) (count - 1);
                float fade = 1f - t;

                if (rainbow.getValue()) {
                    float hue = (now / 6000f + t * 0.35f) % 1f;
                    base = new Color(Color.HSBtoRGB(hue, 0.75f, 1f));
                }

                float pointSize = size.getValue() * (0.35f + 0.65f * fade);
                int alpha = (int) (170 * fade * fade);
                if (alpha <= 3) {
                    idx++;
                    continue;
                }

                matrices.pushPose();
                matrices.translate((float) (point.x - cam.x), (float) (point.y - cam.y), (float) (point.z - cam.z));
                matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
                matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

                Matrix4f matrix = matrices.last().pose();
                float half = pointSize;
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                buffer.addVertex(matrix, -half, -half, 0).setColor(base.getRed(), base.getGreen(), base.getBlue(), 0);
                buffer.addVertex(matrix, -half, half, 0).setColor(base.getRed(), base.getGreen(), base.getBlue(), alpha / 2);
                buffer.addVertex(matrix, half, half, 0).setColor(base.getRed(), base.getGreen(), base.getBlue(), alpha);
                buffer.addVertex(matrix, half, -half, 0).setColor(base.getRed(), base.getGreen(), base.getBlue(), alpha / 2);
                BufferRenderer.drawWithGlobalProgram(buffer.build());

                matrices.popPose();
                idx++;
            }
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
