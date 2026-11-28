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

public class LeafCyclone extends Module {

    private final NumberSetting density = new NumberSetting("Плотность", 30f, 6f, 80f, 2f);
    private final NumberSetting radius = new NumberSetting("Радиус", 2.5f, 0.5f, 8f, 0.25f);
    private final NumberSetting height = new NumberSetting("Высота", 2f, 0.5f, 6f, 0.25f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0.2f, 4f, 0.1f);
    private final NumberSetting size = new NumberSetting("Размер", 0.16f, 0.05f, 0.4f, 0.01f);

    private final List<float[]> leaves = new ArrayList<>();
    private final Random rnd = new Random();

    public LeafCyclone() {
        super("LeafCyclone", Category.Render, "Спиральный вихрь листьев вокруг игрока");
        getSettings().add(density);
        getSettings().add(radius);
        getSettings().add(height);
        getSettings().add(speed);
        getSettings().add(size);
    }

    @Override
    public void onDisable() {
        leaves.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        int target = (int) (float) density.getValue();
        while (leaves.size() < target) leaves.add(new float[]{rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat()});
        while (leaves.size() > target) leaves.remove(leaves.size() - 1);

        for (float[] l : leaves) l[0] = (l[0] + 0.01f * speed.getValue()) % 1f;
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (leaves.isEmpty() || fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        Vec3 pos = mc.player.getPosition(event.getTickDelta());

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        float r = radius.getValue();
        float h = height.getValue();
        float sz = size.getValue();
        float spin = System.currentTimeMillis() / 1000f;

        for (float[] l : leaves) {
            double ang = l[0] * Math.PI * 2;
            double y = l[1] * h;
            double curR = r * (1.0 - y / h * 0.5);
            float x = (float) (pos.x + Math.cos(ang) * curR - cam.x);
            float yy = (float) (pos.y + y - cam.y);
            float z = (float) (pos.z + Math.sin(ang) * curR - cam.z);

            matrices.pushPose();
            matrices.translate(x, yy, z);
            matrices.mulPose(Axis.YP.rotationDegrees(spin * 180f * speed.getValue() + l[2] * 360f));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int alpha = 200;
            int green = 110 + (int) (60 * l[2]);
            buffer.addVertex(m, -sz * 0.6f, -sz, 0).setColor(90, green, 40, alpha);
            buffer.addVertex(m, sz * 0.6f, -sz, 0).setColor(90, green, 40, alpha);
            buffer.addVertex(m, sz * 0.6f, sz, 0).setColor(90, green, 40, alpha);
            buffer.addVertex(m, -sz * 0.6f, sz, 0).setColor(90, green, 40, alpha);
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
