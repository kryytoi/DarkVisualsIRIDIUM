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

public class EchoTrail extends Module {

    private final NumberSetting max = new NumberSetting("Количество эхо", 6f, 2f, 16f, 1f);
    private final NumberSetting interval = new NumberSetting("Интервал (тик)", 3f, 1f, 20f, 1f);
    private final NumberSetting lifespan = new NumberSetting("Жизнь (сек)", 1.5f, 0.3f, 5f, 0.1f);

    private static final class Echo {
        final double x, y, z;
        final long born;

        Echo(double x, double y, double z, long born) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.born = born;
        }
    }

    private final Deque<Echo> echoes = new ArrayDeque<>();
    private int tickCounter = 0;

    public EchoTrail() {
        super("EchoTrail", Category.Render, "Эхо-силуэты игрока при движении");
        getSettings().add(max);
        getSettings().add(interval);
        getSettings().add(lifespan);
    }

    @Override
    public void onDisable() {
        echoes.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        tickCounter++;
        if (tickCounter >= interval.getValue()) {
            tickCounter = 0;
            echoes.addLast(new Echo(
                    mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                    System.currentTimeMillis()));
        }

        long lifeMs = (long) (lifespan.getValue() * 1000L);
        long now = System.currentTimeMillis();
        while (!echoes.isEmpty() && now - echoes.peekFirst().born > lifeMs) echoes.pollFirst();
        while (echoes.size() > max.getValue()) echoes.pollFirst();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (echoes.isEmpty() || fullNullCheck()) return;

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

        for (Echo e : echoes) {
            float age = (now - e.born) / (float) lifeMs;
            if (age >= 1f) continue;
            float fade = 1f - age;

            matrices.pushPose();
            matrices.translate((float) (e.x - cam.x), (float) (e.y - cam.y), (float) (e.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int alpha = (int) (170 * fade);
            float w = 0.3f;
            float h = 1.8f;
            buffer.addVertex(m, -w, 0, 0).setColor(120, 200, 255, alpha);
            buffer.addVertex(m, -w, h, 0).setColor(120, 200, 255, alpha);
            buffer.addVertex(m, w, h, 0).setColor(120, 200, 255, alpha);
            buffer.addVertex(m, w, 0, 0).setColor(120, 200, 255, alpha);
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
