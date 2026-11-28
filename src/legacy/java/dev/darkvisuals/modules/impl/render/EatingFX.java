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

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

public class EatingFX extends Module {

    private static final long CRUMB_TTL_MS = 700L;

    private final NumberSetting density =
            new NumberSetting("Плотность", 8f, 2f, 24f, 1f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.05f, 0.02f, 0.12f, 0.005f);

    private static final Color[] CRUMB_COLORS = {
            new Color(200, 140, 70), new Color(170, 110, 55),
            new Color(225, 180, 100), new Color(150, 95, 60)
    };

    private static final class Crumb {
        Vec3 pos;
        final Vec3 velocity;
        final long birth;
        final float size;
        final Color color;
        final float phase;

        Crumb(Vec3 pos, Vec3 velocity, float size, Color color, float phase) {
            this.pos = pos;
            this.velocity = velocity;
            this.birth = System.currentTimeMillis();
            this.size = size;
            this.color = color;
            this.phase = phase;
        }
    }

    private final List<Crumb> crumbs = new ArrayList<>();
    private final Random rnd = new Random();

    public EatingFX() {
        super("EatingFX", Category.Render, "Крошки при поедании еды");
        getSettings().add(density);
        getSettings().add(size);
    }

    @Override
    public void onDisable() {
        crumbs.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        long now = System.currentTimeMillis();
        Iterator<Crumb> it = crumbs.iterator();
        while (it.hasNext()) {
            Crumb crumb = it.next();
            if (now - crumb.birth >= CRUMB_TTL_MS) {
                it.remove();
                continue;
            }
            crumb.pos = crumb.pos.add(crumb.velocity);
        }

        if (!mc.player.isUsingItem()) return;

        float yawRad = (float) Math.toRadians(mc.player.getYRot());
        float pitchRad = (float) Math.toRadians(mc.player.getXRot());
        Vec3 look = new Vec3(
                -Math.sin(yawRad) * Math.cos(pitchRad),
                -Math.sin(pitchRad),
                Math.cos(yawRad) * Math.cos(pitchRad));
        Vec3 mouth = mc.player.position().add(0, mc.player.getEyeHeight(mc.player.getPose()) - 0.25, 0).add(look.scale(0.35));

        if (mc.player.tickCount % 2 != 0) return;
        int count = (int) (float) density.getValue() / 4 + 1;
        for (int i = 0; i < count && crumbs.size() < density.getValue(); i++) {
            Vec3 vel = look.scale(0.06)
                    .add((rnd.nextDouble() - 0.5) * 0.05, -rnd.nextDouble() * 0.03, (rnd.nextDouble() - 0.5) * 0.05);
            crumbs.add(new Crumb(
                    mouth.add((rnd.nextDouble() - 0.5) * 0.15, (rnd.nextDouble() - 0.5) * 0.1, (rnd.nextDouble() - 0.5) * 0.15),
                    vel,
                    0.6f + rnd.nextFloat() * 0.8f,
                    CRUMB_COLORS[rnd.nextInt(CRUMB_COLORS.length)],
                    rnd.nextFloat() * (float) (Math.PI * 2)));
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (crumbs.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        for (Crumb crumb : crumbs) {
            float lifeT = (now - crumb.birth) / (float) CRUMB_TTL_MS;
            float fadeIn = Mth.clamp(lifeT / 0.1f, 0f, 1f);
            float fadeOut = Mth.clamp((1f - lifeT) / 0.4f, 0f, 1f);
            float spin = Mth.sin(now / 90f + crumb.phase) * 0.5f;
            int alpha = (int) (230 * fadeIn * fadeOut);
            if (alpha <= 3) continue;

            matrices.pushPose();
            matrices.translate((float) (crumb.pos.x - cam.x), (float) (crumb.pos.y - cam.y), (float) (crumb.pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot() + spin * 20f));

            Matrix4f matrix = matrices.last().pose();
            float half = size.getValue() * crumb.size;
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.addVertex(matrix, -half, -half, 0).setColor(crumb.color.getRed(), crumb.color.getGreen(), crumb.color.getBlue(), alpha);
            buffer.addVertex(matrix, -half, half, 0).setColor(crumb.color.getRed(), crumb.color.getGreen(), crumb.color.getBlue(), alpha);
            buffer.addVertex(matrix, half, half, 0).setColor(crumb.color.getRed(), crumb.color.getGreen(), crumb.color.getBlue(), alpha);
            buffer.addVertex(matrix, half, -half, 0).setColor(crumb.color.getRed(), crumb.color.getGreen(), crumb.color.getBlue(), alpha);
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
