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
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class FireAura extends Module {

    private static final long EMBER_TTL_MS = 1800L;

    private final NumberSetting density =
            new NumberSetting("Плотность", 5f, 0f, 20f, 1f);
    private final NumberSetting riseSpeed =
            new NumberSetting("Скорость подъёма", 1.0f, 0.2f, 3.0f, 0.1f);
    private final NumberSetting radius =
            new NumberSetting("Радиус", 1.2f, 0.3f, 4.0f, 0.1f);
    private final NumberSetting flicker =
            new NumberSetting("Мерцание", 1.0f, 0f, 2.0f, 0.1f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.09f, 0.02f, 0.3f, 0.01f);

    private final List<Ember> embers = new ArrayList<>();
    private final Random rnd = new Random();

    public FireAura() {
        super("FireAura", Category.Render, "Огненная аура: угольки поднимаются вокруг игрока");
        getSettings().add(density);
        getSettings().add(riseSpeed);
        getSettings().add(radius);
        getSettings().add(flicker);
        getSettings().add(size);
    }

    @Override
    public void onDisable() {
        embers.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        int count = (int) (float) density.getValue();
        for (int i = 0; i < count; i++) {
            double ang = rnd.nextDouble() * Math.PI * 2;
            double dist = radius.getValue() * (0.2 + 0.8 * rnd.nextDouble());
            embers.add(new Ember(mc.player.position().add(
                    Math.cos(ang) * dist,
                    -0.4 + rnd.nextDouble() * 0.6,
                    Math.sin(ang) * dist)));
        }

        Iterator<Ember> it = embers.iterator();
        while (it.hasNext()) {
            Ember e = it.next();
            e.age++;

            e.vel = e.vel.add(0, 0.006 * riseSpeed.getValue(), 0);
            e.vel = new Vec3(
                    e.vel.x + (rnd.nextDouble() - 0.5) * 0.004 * riseSpeed.getValue(),
                    e.vel.y,
                    e.vel.z + (rnd.nextDouble() - 0.5) * 0.004 * riseSpeed.getValue());
            e.vel = new Vec3(e.vel.x * 0.98, e.vel.y * 0.995, e.vel.z * 0.98);
            e.pos = e.pos.add(e.vel);

            if (System.currentTimeMillis() - e.birth >= e.ttl
                    || e.pos.y - mc.player.position().y > 3.5) {
                it.remove();
            }
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (embers.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Ember e : embers) {
            float lifeT = (now - e.birth) / (float) e.ttl;

            float fade = Mth.clamp(1f - lifeT, 0f, 1f);
            float ignite = Mth.clamp(lifeT / 0.1f, 0f, 1f);

            float flick = 1f - flicker.getValue() * 0.4f * Mth.abs(Mth.sin(now / 120f + e.phase * 3f));
            int alpha = (int) (230 * fade * ignite * flick);
            if (alpha <= 3) continue;

            float hot = Mth.clamp(1f - lifeT * 1.4f, 0f, 1f);
            int r = (int) (255);
            int g = (int) (60 + 110 * hot);
            int b = (int) (20 + 40 * hot * hot);

            matrices.pushPose();
            matrices.translate((float) (e.pos.x - cam.x), (float) (e.pos.y - cam.y), (float) (e.pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f matrix = matrices.last().pose();
            float half = size.getValue() * (0.6f + 0.6f * flick) * (0.5f + 0.5f * fade);
            int mid = alpha / 2;

            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setColor(r, g, b, 0);
            buffer.addVertex(matrix, -half, half, 0).setColor(r, g, b, mid);
            buffer.addVertex(matrix, half, half, 0).setColor(r, g, b, alpha);
            buffer.addVertex(matrix, half, -half, 0).setColor(r, g, b, mid);
            BufferRenderer.drawWithGlobalProgram(buffer.build());

            matrices.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private static final class Ember {
        Vec3 pos;
        Vec3 vel;
        final float phase;
        final long birth = System.currentTimeMillis();
        final long ttl;
        int age;

        Ember(Vec3 pos) {
            this.pos = pos;
            Random random = new Random();
            this.vel = new Vec3(
                    (random.nextDouble() - 0.5) * 0.03,
                    0.02 + random.nextDouble() * 0.03,
                    (random.nextDouble() - 0.5) * 0.03);
            this.phase = random.nextFloat() * (float) (Math.PI * 2);
            this.ttl = EMBER_TTL_MS + (long) (random.nextDouble() * 900L);
        }
    }
}
