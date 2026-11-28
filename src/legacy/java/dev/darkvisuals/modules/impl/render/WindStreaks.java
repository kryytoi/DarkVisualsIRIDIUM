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

public class WindStreaks extends Module {

    private final NumberSetting count = new NumberSetting("Количество", 26f, 6f, 80f, 2f);
    private final NumberSetting length = new NumberSetting("Длина", 2.4f, 0.5f, 8f, 0.2f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0.2f, 4f, 0.1f);
    private final NumberSetting spread = new NumberSetting("Разброс", 5f, 1f, 16f, 1f);
    private final NumberSetting height = new NumberSetting("Высота", 3f, 1f, 12f, 0.5f);

    private final List<float[]> active = new ArrayList<>();
    private final Random rnd = new Random();

    public WindStreaks() {
        super("WindStreaks", Category.Render, "Линии ветра, проносящиеся мимо игрока");
        getSettings().add(count);
        getSettings().add(length);
        getSettings().add(speed);
        getSettings().add(spread);
        getSettings().add(height);
    }

    @Override
    public void onDisable() {
        active.clear();
        super.onDisable();
    }

    private void spawn() {
        float[] p = new float[4];
        p[0] = (rnd.nextFloat() - 0.5f) * spread.getValue() * 2f;
        p[1] = rnd.nextFloat() * height.getValue();
        p[2] = rnd.nextBoolean() ? 1f : -1f;
        p[3] = (rnd.nextFloat() - 0.5f) * spread.getValue() * 2f;
        active.add(p);
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        int target = (int) (float) count.getValue();
        while (active.size() < target) spawn();
        while (active.size() > target) active.remove(active.size() - 1);

        float sp = speed.getValue() * 0.25f;
        for (float[] p : active) {
            p[0] += Math.signum(p[2]) * sp;
            p[1] += sp * 0.06f;
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (active.isEmpty() || fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        Vec3 pos = mc.player.getPosition(event.getTickDelta());

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        float len = length.getValue();
        float maxSpread = spread.getValue() * 2f;

        for (float[] p : active) {
            if (Math.abs(p[0]) > maxSpread) continue;

            double px = pos.x + p[0] - cam.x;
            double py = pos.y + p[1] - cam.y;
            double pz = pos.z + p[3] - cam.z;

            matrices.pushPose();
            matrices.translate((float) px, (float) py, (float) pz);
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int alpha = 90;
            float h = 0.035f;
            float s = Math.signum(p[2]);
            buffer.addVertex(m, 0, -h, 0).setColor(200, 220, 255, alpha);
            buffer.addVertex(m, 0, h, 0).setColor(200, 220, 255, alpha);
            buffer.addVertex(m, s * len, h, 0).setColor(200, 220, 255, alpha);
            buffer.addVertex(m, s * len, -h, 0).setColor(200, 220, 255, alpha);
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
