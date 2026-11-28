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

public class AmbientMotes extends Module {

    private static final long MOTE_TTL_MS = 6000L;

    private final NumberSetting density =
            new NumberSetting("Плотность", 40f, 5f, 150f, 5f);
    private final NumberSetting radius =
            new NumberSetting("Радиус", 8f, 3f, 20f, 1f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.06f, 0.02f, 0.2f, 0.01f);
    private final BooleanSetting onlyNight = new BooleanSetting("Только ночью", false);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(255, 220, 140, 255).getRGB());

    private final List<Mote> motes = new ArrayList<>();
    private final Random rnd = new Random();

    public AmbientMotes() {
        super("AmbientMotes", Category.Render, "Золотая пыль, парящая вокруг игрока");
        getSettings().add(density);
        getSettings().add(radius);
        getSettings().add(size);
        getSettings().add(onlyNight);
        getSettings().add(color);
    }

    @Override
    public void onDisable() {
        motes.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        if (onlyNight.getValue() && !mc.level.isDarkOutside()) {
            motes.clear();
            return;
        }

        while (motes.size() < density.getValue()) {
            motes.add(new Mote(mc.player.position().add(
                    (rnd.nextDouble() - 0.5) * 2 * radius.getValue(),
                    (rnd.nextDouble() - 0.5) * 4,
                    (rnd.nextDouble() - 0.5) * 2 * radius.getValue())));
        }
        while (motes.size() > density.getValue()) {
            motes.remove(motes.size() - 1);
        }

        Iterator<Mote> it = motes.iterator();
        while (it.hasNext()) {
            Mote mote = it.next();
            mote.prevPos = mote.pos;
            mote.age++;

            double t = mote.age / 40.0;
            mote.pos = mote.pos.add(
                    Math.sin(t * 0.35 + mote.phase) * 0.012,
                    Math.sin(t * 0.22 + mote.phase * 2.0) * 0.008 + 0.002,
                    Math.cos(t * 0.28 + mote.phase * 0.7) * 0.012);

            long age = System.currentTimeMillis() - mote.birth;
            if (age >= MOTE_TTL_MS
                    || mote.pos.distanceTo(mc.player.position()) > radius.getValue() * 1.6) {

                mote.pos = mc.player.position().add(
                        (rnd.nextDouble() - 0.5) * 2 * radius.getValue(),
                        (rnd.nextDouble() - 0.5) * 4,
                        (rnd.nextDouble() - 0.5) * 2 * radius.getValue());
                mote.prevPos = mote.pos;
                mote.birth = System.currentTimeMillis();
                mote.age = 0;
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (motes.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        Color c = color.getColor();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Mote mote : motes) {
            float lifeT = (now - mote.birth) / (float) MOTE_TTL_MS;

            float fadeIn = Mth.clamp(lifeT / 0.15f, 0f, 1f);
            float fadeOut = Mth.clamp((1f - lifeT) / 0.15f, 0f, 1f);

            float twinkle = 0.6f + 0.4f * Mth.sin(now / 400f + mote.phase * 5f);
            int alpha = (int) (160 * fadeIn * fadeOut * twinkle);
            if (alpha <= 3) continue;

            matrices.pushPose();
            matrices.translate((float) (mote.pos.x - cam.x), (float) (mote.pos.y - cam.y), (float) (mote.pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f matrix = matrices.last().pose();
            float half = size.getValue() * twinkle;
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), 0);
            buffer.addVertex(matrix, -half, half, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha / 2);
            buffer.addVertex(matrix, half, half, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, half, -half, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha / 2);
            BufferRenderer.drawWithGlobalProgram(buffer.build());

            matrices.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static final class Mote {
        Vec3 pos, prevPos;
        final float phase;
        long birth = System.currentTimeMillis();
        int age;

        Mote(Vec3 pos) {
            this.pos = pos;
            this.prevPos = pos;
            this.phase = new Random().nextFloat() * (float) (Math.PI * 2);
        }
    }
}
