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
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class Snowfall extends Module {

    private final NumberSetting density =
            new NumberSetting("Плотность", 24f, 4f, 80f, 2f);
    private final NumberSetting radius =
            new NumberSetting("Радиус", 14f, 4f, 32f, 1f);
    private final NumberSetting fallSpeed =
            new NumberSetting("Скорость падения", 1.0f, 0.2f, 3.0f, 0.1f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.09f, 0.03f, 0.3f, 0.01f);
    private final BooleanSetting blizzard =
            new BooleanSetting("Метель", false);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(240, 248, 255, 220).getRGB());

    private static final class Flake {
        Vec3 pos;
        final float swaySpeed;
        final float swayPhase;
        int age;

        Flake(Vec3 pos, float swaySpeed, float swayPhase) {
            this.pos = pos;
            this.swaySpeed = swaySpeed;
            this.swayPhase = swayPhase;
        }
    }

    private final List<Flake> flakes = new ArrayList<>();
    private final Random rnd = new Random();

    public Snowfall() {
        super("Snowfall", Category.Render, "Снегопад вокруг игрока в любом биоме");
        getSettings().add(density);
        getSettings().add(radius);
        getSettings().add(fallSpeed);
        getSettings().add(size);
        getSettings().add(blizzard);
        getSettings().add(color);
    }

    @Override
    public void onDisable() {
        flakes.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        int target = (int) (float) density.getValue();
        float r = radius.getValue();

        while (flakes.size() < target) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = r * (0.2 + 0.8 * rnd.nextDouble());
            flakes.add(new Flake(
                    mc.player.position().add(Math.cos(ang) * dist, 5 + rnd.nextDouble() * 8, Math.sin(ang) * dist),
                    0.04f + rnd.nextFloat() * 0.08f,
                    rnd.nextFloat() * (float) Math.PI * 2));
        }

        float wind = blizzard.getValue() ? 0.12f : 0.03f;
        float speed = fallSpeed.getValue();

        Iterator<Flake> it = flakes.iterator();
        while (it.hasNext()) {
            Flake f = it.next();
            f.age++;
            f.pos = f.pos.add(
                    Math.sin(f.age * f.swaySpeed + f.swayPhase) * wind,
                    -0.045 * speed,
                    Math.cos(f.age * f.swaySpeed * 0.8 + f.swayPhase) * wind);

            if (f.pos.y < mc.player.getY() - 10
                    || f.pos.distanceTo(mc.player.position()) > r * 1.6) {
                it.remove();
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (flakes.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        float camYaw = mc.gameRenderer.getMainCamera().yRot();
        float camPitch = mc.gameRenderer.getMainCamera().xRot();
        Color base = color.getColor();
        float half = size.getValue();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Flake f : flakes) {
            float fade = Mth.clamp(f.age / 12f, 0f, 1f);
            int alpha = (int) (base.getAlpha() * fade);
            if (alpha <= 4) continue;
            Color c = new Color(base.getRed(), base.getGreen(), base.getBlue(), alpha);

            matrices.pushPose();
            matrices.translate((float) (f.pos.x - cam.x), (float) (f.pos.y - cam.y), (float) (f.pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-camYaw));
            matrices.mulPose(Axis.XP.rotationDegrees(camPitch));

            Matrix4f matrix = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setColor(c.getRGB());
            buffer.addVertex(matrix, half, -half, 0).setColor(c.getRGB());
            buffer.addVertex(matrix, half, half, 0).setColor(c.getRGB());
            buffer.addVertex(matrix, -half, half, 0).setColor(c.getRGB());
            BufferRenderer.drawWithGlobalProgram(buffer.build());

            matrices.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
