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
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;

public class HeartTrail extends Module {

    private final NumberSetting density = new NumberSetting("Плотность", 12f, 2f, 40f, 2f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0.2f, 3f, 0.1f);
    private final NumberSetting size = new NumberSetting("Размер", 0.22f, 0.05f, 0.8f, 0.02f);
    private final NumberSetting lifespan = new NumberSetting("Жизнь (сек)", 1.6f, 0.3f, 5f, 0.1f);

    private static final class Heart {
        double x, y, z, vx, vy;
        long born;
    }

    private final Deque<Heart> hearts = new ArrayDeque<>();
    private final Random rnd = new Random();
    private int tickCounter = 0;

    public HeartTrail() {
        super("HeartTrail", Category.Render, "Дорожка из сердечек за игроком");
        getSettings().add(density);
        getSettings().add(speed);
        getSettings().add(size);
        getSettings().add(lifespan);
    }

    @Override
    public void onDisable() {
        hearts.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        tickCounter++;
        if (tickCounter % 3 == 0) {
            Heart h = new Heart();
            h.x = mc.player.getX() + (rnd.nextDouble() - 0.5) * 0.8;
            h.y = mc.player.getY() + 0.6 + rnd.nextDouble() * 0.6;
            h.z = mc.player.getZ() + (rnd.nextDouble() - 0.5) * 0.8;
            h.vx = (rnd.nextDouble() - 0.5) * 0.15;
            h.vy = 0.08 + rnd.nextDouble() * 0.1;
            h.born = System.currentTimeMillis();
            hearts.addLast(h);
        }

        long lifeMs = (long) (lifespan.getValue() * 1000L);
        long now = System.currentTimeMillis();
        while (!hearts.isEmpty() && now - hearts.peekFirst().born > lifeMs) hearts.pollFirst();
        while (hearts.size() > density.getValue()) hearts.pollFirst();

        for (Heart h : hearts) {
            h.x += h.vx * speed.getValue();
            h.y += h.vy * speed.getValue();
            h.vx *= 0.97;
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (hearts.isEmpty() || fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        long lifeMs = (long) (lifespan.getValue() * 1000L);

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        float baseSize = size.getValue();

        for (Heart h : hearts) {
            float age = (now - h.born) / (float) lifeMs;
            if (age >= 1f) continue;
            float fade = 1f - age;
            float pulse = 1f + 0.25f * (float) Math.sin(age * 8f);
            float sz = baseSize * fade * pulse;

            matrices.pushPose();
            matrices.translate((float) (h.x - cam.x), (float) (h.y - cam.y), (float) (h.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int alpha = (int) (230 * fade);

            buffer.addVertex(m, -sz, -sz * 0.3f, 0).setColor(255, 80, 120, alpha);
            buffer.addVertex(m, -sz, sz * 0.4f, 0).setColor(255, 80, 120, alpha);
            buffer.addVertex(m, 0, sz, 0).setColor(255, 80, 120, alpha);
            buffer.addVertex(m, 0, sz * 0.2f, 0).setColor(255, 80, 120, alpha);
            buffer.addVertex(m, 0, sz * 0.4f, 0).setColor(255, 80, 120, alpha);
            buffer.addVertex(m, 0, sz, 0).setColor(255, 80, 120, alpha);
            buffer.addVertex(m, sz, sz * 0.4f, 0).setColor(255, 80, 120, alpha);
            buffer.addVertex(m, sz, -sz * 0.3f, 0).setColor(255, 80, 120, alpha);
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
