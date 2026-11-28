package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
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

public class SprintFX extends Module {

    private static final long STREAK_TTL_MS = 320L;

    private final NumberSetting density =
            new NumberSetting("Плотность", 14f, 2f, 40f, 1f);
    private final NumberSetting length =
            new NumberSetting("Длина", 1.4f, 0.4f, 4f, 0.1f);
    private final NumberSetting width =
            new NumberSetting("Ширина", 0.05f, 0.01f, 0.2f, 0.01f);
    private final NumberSetting spread =
            new NumberSetting("Разброс", 2.2f, 0.5f, 6f, 0.1f);
    private final BooleanSetting rainbow = new BooleanSetting("Радуга", false);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(160, 200, 255, 255).getRGB());

    private static final class Streak {
        Vec3 pos;
        final Vec3 dir;
        final long birth;
        final float sizeMul;

        Streak(Vec3 pos, Vec3 dir, float sizeMul) {
            this.pos = pos;
            this.dir = dir;
            this.birth = System.currentTimeMillis();
            this.sizeMul = sizeMul;
        }
    }

    private final List<Streak> streaks = new ArrayList<>();
    private final Random rnd = new Random();

    public SprintFX() {
        super("SprintFX", Category.Render, "Скоростные линии при спринте");
        getSettings().add(density);
        getSettings().add(length);
        getSettings().add(width);
        getSettings().add(spread);
        getSettings().add(rainbow);
        getSettings().add(color);
    }

    @Override
    public void onDisable() {
        streaks.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        long now = System.currentTimeMillis();
        Iterator<Streak> it = streaks.iterator();
        while (it.hasNext()) {
            Streak s = it.next();
            s.pos = s.pos.add(s.dir.scale(0.18));
            if (now - s.birth >= STREAK_TTL_MS) it.remove();
        }

        if (!mc.player.isSprinting()) return;

        Vec3 vel = mc.player.getDeltaMovement();
        Vec3 flat = new Vec3(vel.x, 0, vel.z);
        if (flat.lengthSqr() < 0.02) return;
        Vec3 dir = flat.normalize();

        int target = (int) (float) density.getValue();
        int spawn = Math.max(1, target / 3);
        for (int i = 0; i < spawn && streaks.size() < target; i++) {

            double behind = 0.6 + rnd.nextDouble() * spread.getValue() * 0.5;
            double offSide = (rnd.nextDouble() - 0.5) * spread.getValue();
            double offY = (rnd.nextDouble() - 0.35) * 1.6;
            Vec3 perpendicular = new Vec3(-dir.z, 0, dir.x);
            Vec3 pos = mc.player.position()
                    .subtract(dir.scale(behind))
                    .add(perpendicular.scale(offSide))
                    .add(0, offY, 0);
            streaks.add(new Streak(pos, dir, 0.6f + rnd.nextFloat() * 0.8f));
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (streaks.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        Color base = color.getColor();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Streak s : streaks) {
            float lifeT = (now - s.birth) / (float) STREAK_TTL_MS;
            float fadeIn = Mth.clamp(lifeT / 0.12f, 0f, 1f);
            float fadeOut = 1f - lifeT;
            int alpha = (int) (150 * fadeIn * fadeOut * fadeOut);
            if (alpha <= 3) continue;

            Color c = base;
            if (rainbow.getValue()) {
                float hue = (now / 4000f + s.birth % 1000f / 1000f) % 1f;
                c = new Color(Color.HSBtoRGB(hue, 0.7f, 1f));
            }

            float len = length.getValue() * s.sizeMul;
            float wid = width.getValue() * s.sizeMul;

            Vec3 d = s.dir;
            Vec3 p = new Vec3(-d.z, 0, d.x);
            Vec3 center = s.pos.subtract(cam);

            Vec3 a = center.subtract(d.scale(len / 2)).subtract(p.scale(wid / 2));
            Vec3 b = center.subtract(d.scale(len / 2)).add(p.scale(wid / 2));
            Vec3 c2 = center.add(d.scale(len / 2)).add(p.scale(wid / 2));
            Vec3 e = center.add(d.scale(len / 2)).subtract(p.scale(wid / 2));

            Matrix4f matrix = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.addVertex(matrix, (float) a.x, (float) a.y, (float) a.z).setColor(c.getRed(), c.getGreen(), c.getBlue(), 0);
            buffer.addVertex(matrix, (float) b.x, (float) b.y, (float) b.z).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, (float) c2.x, (float) c2.y, (float) c2.z).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, (float) e.x, (float) e.y, (float) e.z).setColor(c.getRed(), c.getGreen(), c.getBlue(), 0);
            BufferRenderer.drawWithGlobalProgram(buffer.build());
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
