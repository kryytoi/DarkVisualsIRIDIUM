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

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class BubbleStream extends Module {

    private final NumberSetting density = new NumberSetting("Плотность", 18f, 4f, 60f, 2f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0.2f, 3f, 0.1f);
    private final NumberSetting size = new NumberSetting("Размер", 0.12f, 0.03f, 0.5f, 0.02f);
    private final NumberSetting spread = new NumberSetting("Разброс", 1.5f, 0.2f, 5f, 0.2f);

    private final List<float[]> bubbles = new ArrayList<>();
    private final Random rnd = new Random();

    public BubbleStream() {
        super("BubbleStream", Category.Render, "Поток пузырей из-под воды");
        getSettings().add(density);
        getSettings().add(speed);
        getSettings().add(size);
        getSettings().add(spread);
    }

    @Override
    public void onDisable() {
        bubbles.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        int target = (int) (float) density.getValue();
        while (bubbles.size() < target) {
            bubbles.add(new float[]{
                    (rnd.nextFloat() - 0.5f) * spread.getValue(),
                    -rnd.nextFloat() * 2f,
                    (rnd.nextFloat() - 0.5f) * spread.getValue(),
                    rnd.nextFloat()});
        }
        while (bubbles.size() > target) bubbles.remove(bubbles.size() - 1);

        for (float[] b : bubbles) {
            b[1] += 0.05f * speed.getValue();
            if (b[1] > 4f) b[1] = -2f;
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (bubbles.isEmpty() || fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        Vec3 pos = mc.player.getPosition(event.getTickDelta());

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        float sz = size.getValue();
        for (float[] b : bubbles) {
            float wobble = (float) Math.sin(b[3] * 6.28f + b[1] * 3f) * 0.15f;
            float x = (float) (pos.x + b[0] + wobble - cam.x);
            float y = (float) (pos.y + b[1] - cam.y);
            float z = (float) (pos.z + b[2] - cam.z);

            matrices.pushPose();
            matrices.translate(x, y, z);
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int alpha = (int) (160 * (1f - b[1] / 4f));
            buffer.addVertex(m, -sz, -sz, 0).setColor(120, 200, 255, alpha);
            buffer.addVertex(m, -sz, sz, 0).setColor(120, 200, 255, alpha);
            buffer.addVertex(m, sz, sz, 0).setColor(120, 200, 255, alpha);
            buffer.addVertex(m, sz, -sz, 0).setColor(120, 200, 255, alpha);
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
