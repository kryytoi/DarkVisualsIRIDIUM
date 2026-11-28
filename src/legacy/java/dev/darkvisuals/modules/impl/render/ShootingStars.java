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
import dev.darkvisuals.client.util.animations.Easing;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class ShootingStars extends Module {

    private final NumberSetting frequency =
            new NumberSetting("Частота (сек)", 8f, 2f, 30f, 1f);
    private final NumberSetting speed =
            new NumberSetting("Скорость", 1.0f, 0.3f, 3.0f, 0.1f);
    private final NumberSetting length =
            new NumberSetting("Длина хвоста", 24f, 6f, 60f, 2f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.8f, 0.3f, 2.0f, 0.1f);
    private final BooleanSetting onlyNight = new BooleanSetting("Только ночью", true);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(230, 240, 255, 255).getRGB());

    private final Random rnd = new Random();
    private final List<Star> stars = new ArrayList<>();
    private long nextSpawnMs = 0;

    public ShootingStars() {
        super("ShootingStars", Category.Render, "Падающие звёзды, прочерчивающие небо");
        getSettings().add(frequency);
        getSettings().add(speed);
        getSettings().add(length);
        getSettings().add(size);
        getSettings().add(onlyNight);
        getSettings().add(color);
    }

    @Override
    public void onDisable() {
        stars.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        long now = System.currentTimeMillis();
        if (now >= nextSpawnMs) {
            nextSpawnMs = now + (long) (frequency.getValue() * 1000 * (0.6 + rnd.nextDouble() * 0.8));
            if (!onlyNight.getValue() || mc.level.isDarkOutside()) {
                spawnStar();
            }
        }

        Iterator<Star> it = stars.iterator();
        while (it.hasNext()) {
            Star star = it.next();
            star.progress += 0.02f * speed.getValue();
            if (star.progress >= 1f) it.remove();
        }
    }

    private void spawnStar() {

        double theta = rnd.nextDouble() * Math.PI * 2;
        double phi = 0.35 + rnd.nextDouble() * 0.45;
        double radius = 140;

        Vec3 center = mc.player.position();
        Vec3 start = center.add(
                Math.cos(theta) * Math.cos(phi) * radius,
                Math.sin(phi) * radius,
                Math.sin(theta) * Math.cos(phi) * radius);

        double dirAngle = theta + (rnd.nextBoolean() ? 1 : -1) * (0.6 + rnd.nextDouble() * 0.8);
        Vec3 dir = new Vec3(
                -Math.sin(dirAngle),
                -0.15 - rnd.nextDouble() * 0.2,
                Math.cos(dirAngle)).normalize();

        stars.add(new Star(start, dir));
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (stars.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        Color c = color.getColor();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Star star : stars) {
            float eased = (float) Easing.LINEAR.apply(star.progress);
            Vec3 head = star.start.add(star.dir.scale(eased * 60f));

            int segments = (int) (float) length.getValue();
            for (int i = 0; i < segments; i++) {
                float f = 1f - i / (float) segments;
                float segFade = f * f * (1f - Mth.clamp(star.progress * 1.15f, 0f, 1f) * 0.3f);
                int alpha = (int) (235 * segFade);
                if (alpha <= 3) continue;

                Vec3 pos = head.subtract(star.dir.scale(i * 0.8f));
                matrices.pushPose();
                matrices.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y), (float) (pos.z - cam.z));
                matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
                matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

                Matrix4f matrix = matrices.last().pose();
                float half = size.getValue() / 2f * (0.25f + 0.75f * f);
                Color warm = new Color(
                        Math.min(255, c.getRed() + (255 - c.getRed()) / 2),
                        Math.min(255, c.getGreen() + (255 - c.getGreen()) / 2),
                        Math.min(255, c.getBlue() + (255 - c.getBlue()) / 2), alpha);

                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                buffer.addVertex(matrix, -half, -half, 0).setColor(warm.getRGB());
                buffer.addVertex(matrix, -half, half, 0).setColor(warm.getRGB());
                buffer.addVertex(matrix, half, half, 0).setColor(warm.getRGB());
                buffer.addVertex(matrix, half, -half, 0).setColor(warm.getRGB());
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

    private static final class Star {
        final Vec3 start;
        final Vec3 dir;
        float progress = 0f;

        Star(Vec3 start, Vec3 dir) {
            this.start = start;
            this.dir = dir;
        }
    }
}
