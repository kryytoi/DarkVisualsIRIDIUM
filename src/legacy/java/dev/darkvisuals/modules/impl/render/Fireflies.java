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

public class Fireflies extends Module {

    private static final Identifier FIREFLY_TEXTURE = darkvisuals.id("particles/firefly.png");

    private final NumberSetting density =
            new NumberSetting("Плотность", 24f, 4f, 80f, 2f);
    private final NumberSetting radius =
            new NumberSetting("Радиус", 14f, 5f, 32f, 1f);
    private final NumberSetting speed =
            new NumberSetting("Скорость", 1.0f, 0.2f, 3.0f, 0.1f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.25f, 0.1f, 0.8f, 0.05f);
    private final BooleanSetting onlyNight = new BooleanSetting("Только ночью", true);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(190, 255, 120, 255).getRGB());

    private final Random rnd = new Random();
    private final List<Firefly> fireflies = new ArrayList<>();

    public Fireflies() {
        super("Fireflies", Category.Render, "Светлячки, летающие вокруг игрока ночью");
        getSettings().add(density);
        getSettings().add(radius);
        getSettings().add(speed);
        getSettings().add(size);
        getSettings().add(onlyNight);
        getSettings().add(color);
    }

    @Override
    public void onDisable() {
        fireflies.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        if (onlyNight.getValue() && !mc.level.isDarkOutside()) {
            fireflies.clear();
            return;
        }

        while (fireflies.size() < (int) (float) density.getValue()) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = radius.getValue() * (0.3 + 0.7 * rnd.nextDouble());
            fireflies.add(new Firefly(mc.player.position().add(
                    Math.cos(ang) * dist,
                    rnd.nextDouble() * 4 - 0.5,
                    Math.sin(ang) * dist)));
        }
        while (fireflies.size() > (int) (float) density.getValue()) {
            fireflies.remove(fireflies.size() - 1);
        }

        Iterator<Firefly> it = fireflies.iterator();
        while (it.hasNext()) {
            Firefly f = it.next();

            f.vel = f.vel.add(
                    (rnd.nextDouble() - 0.5) * 0.012 * speed.getValue(),
                    (rnd.nextDouble() - 0.5) * 0.008 * speed.getValue(),
                    (rnd.nextDouble() - 0.5) * 0.012 * speed.getValue());
            f.vel = f.vel.scale(0.96);
            f.pos = f.pos.add(f.vel);

            Vec3 center = mc.player.position();
            if (f.pos.distanceTo(center) > radius.getValue()) {
                f.vel = f.vel.add(center.subtract(f.pos).normalize().scale(0.02));
            }
            BlockPos below = BlockPos.containing(f.pos).below();
            if (!mc.level.getBlockState(below).isAir() && f.pos.y < below.above().getY() + 0.3) {
                f.vel = f.vel.add(0, 0.01, 0);
                f.pos = new Vec3(f.pos.x, below.above().getY() + 0.3, f.pos.z);
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fireflies.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShaderTexture(0, FIREFLY_TEXTURE);
        RenderSystem.setShader(ShaderProgramKeys.POSITION_TEX_COLOR);

        Color c = color.getColor();
        for (Firefly f : fireflies) {

            float blink = 0.35f + 0.65f * Mth.clamp(
                    (float) Math.sin(now / 900.0 * f.blinkSpeed + f.blinkPhase), 0f, 1f);
            int alpha = (int) (200 * blink);

            matrices.pushPose();
            matrices.translate((float) (f.pos.x - cam.x), (float) (f.pos.y - cam.y), (float) (f.pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f matrix = matrices.last().pose();
            float half = size.getValue() / 2f * (0.8f + 0.4f * blink);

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

    private static final class Firefly {
        Vec3 pos;
        Vec3 vel = Vec3.ZERO;
        final float blinkSpeed;
        final float blinkPhase;

        Firefly(Vec3 pos) {
            this.pos = pos;
            Random random = new Random();
            this.blinkSpeed = 0.7f + random.nextFloat() * 1.6f;
            this.blinkPhase = random.nextFloat() * (float) (Math.PI * 2);
        }
    }
}
