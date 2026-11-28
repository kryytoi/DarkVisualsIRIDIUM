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
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class SkyLanterns extends Module {

    private final NumberSetting density =
            new NumberSetting("Плотность", 10f, 2f, 30f, 1f);
    private final NumberSetting radius =
            new NumberSetting("Радиус", 16f, 5f, 40f, 1f);
    private final NumberSetting riseSpeed =
            new NumberSetting("Скорость подъёма", 1.0f, 0.2f, 3f, 0.1f);
    private final NumberSetting sway =
            new NumberSetting("Покачивание", 1.0f, 0f, 2f, 0.1f);
    private final NumberSetting glowSize =
            new NumberSetting("Размер свечения", 0.7f, 0.2f, 2.5f, 0.05f);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(255, 185, 90, 255).getRGB());

    private final Random rnd = new Random();
    private final List<Lantern> lanterns = new ArrayList<>();

    public SkyLanterns() {
        super("SkyLanterns", Category.Render, "Небесные фонарики, взмывающие в небо");
        getSettings().add(density);
        getSettings().add(radius);
        getSettings().add(riseSpeed);
        getSettings().add(sway);
        getSettings().add(glowSize);
        getSettings().add(color);
    }

    @Override
    public void onDisable() {
        lanterns.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        int target = (int) (float) density.getValue();
        float r = radius.getValue();

        while (lanterns.size() < target) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = r * (0.2 + 0.8 * rnd.nextDouble());
            lanterns.add(new Lantern(
                    mc.player.position().add(Math.cos(ang) * dist, 0.5 + rnd.nextDouble() * 1.5, Math.sin(ang) * dist),
                    0.025f + rnd.nextFloat() * 0.05f,
                    rnd.nextFloat() * (float) Math.PI * 2,
                    0.85f + rnd.nextFloat() * 0.35f,
                    rnd.nextFloat() * (float) Math.PI * 2,
                    0.9f + rnd.nextFloat() * 0.2f,
                    0.85f + rnd.nextFloat() * 0.3f));
        }
        while (lanterns.size() > target) {
            lanterns.remove(lanterns.size() - 1);
        }

        float speed = riseSpeed.getValue();
        float swayAmount = sway.getValue();

        Iterator<Lantern> it = lanterns.iterator();
        while (it.hasNext()) {
            Lantern l = it.next();
            l.age++;

            l.pos = l.pos.add(
                    Math.sin(l.age * l.swaySpeed + l.swayPhase) * 0.015 * swayAmount,
                    0.03 * speed * l.riseScale,
                    Math.cos(l.age * l.swaySpeed * 0.85 + l.swayPhase) * 0.015 * swayAmount);

            if (l.pos.y > mc.player.getY() + 45
                    || l.pos.distanceTo(mc.player.position()) > r * 2.4) {
                it.remove();
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (lanterns.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        float camYaw = mc.gameRenderer.getMainCamera().yRot();
        float camPitch = mc.gameRenderer.getMainCamera().xRot();
        long now = System.currentTimeMillis();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        Color base = color.getColor();

        for (Lantern l : lanterns) {

            float flicker = 0.78f + 0.22f * (float) Math.sin(now / 550.0 * l.flickerSpeed + l.flickerPhase);
            float glow = glowSize.getValue() * flicker;

            float fade = Math.min(l.age / 14f, 1f);
            float heightFade = Math.max(0f, 1f - (float) ((l.pos.y - mc.player.getY()) / 42f));
            float a = fade * heightFade;
            if (a <= 0.02f) continue;

            Color warm = new Color(
                    Math.min(255, base.getRed()),
                    Math.min(255, (int) (base.getGreen() * l.hueShift)),
                    Math.min(255, (int) (base.getBlue() * l.hueShift)));

            matrices.pushPose();
            matrices.translate((float) (l.pos.x - cam.x), (float) (l.pos.y - cam.y), (float) (l.pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-camYaw));
            matrices.mulPose(Axis.XP.rotationDegrees(camPitch));

            Matrix4f matrix = matrices.last().pose();

            Color glowColor = new Color(warm.getRed(), warm.getGreen(), warm.getBlue(), (int) (95 * a));
            drawQuad(matrix, glow, glowColor);

            Color coreColor = new Color(
                    Math.min(255, warm.getRed() + 60),
                    Math.min(255, warm.getGreen() + 50),
                    Math.min(255, warm.getBlue() + 40),
                    (int) (220 * a));
            drawQuad(matrix, glow * 0.42f, coreColor);

            matrices.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private void drawQuad(Matrix4f matrix, float half, Color color) {
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        buffer.addVertex(matrix, -half, -half, 0).setColor(color.getRGB());
        buffer.addVertex(matrix, half, -half, 0).setColor(color.getRGB());
        buffer.addVertex(matrix, half, half, 0).setColor(color.getRGB());
        buffer.addVertex(matrix, -half, half, 0).setColor(color.getRGB());
        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }

    private static final class Lantern {
        Vec3 pos;
        final float swaySpeed;
        final float swayPhase;
        final float riseScale;
        final float flickerSpeed;
        final float flickerPhase;
        final float hueShift;
        int age;

        Lantern(Vec3 pos, float swaySpeed, float swayPhase, float riseScale,
                float flickerSpeed, float flickerPhase, float hueShift) {
            this.pos = pos;
            this.swaySpeed = swaySpeed;
            this.swayPhase = swayPhase;
            this.riseScale = riseScale;
            this.flickerSpeed = flickerSpeed;
            this.flickerPhase = flickerPhase;
            this.hueShift = hueShift;
        }
    }
}
