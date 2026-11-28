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

import java.util.concurrent.ThreadLocalRandom;

public class TimeWarp extends Module {

    private final NumberSetting rings = new NumberSetting("Количество колец", 5f, 2f, 12f, 1f);
    private final NumberSetting radius = new NumberSetting("Радиус", 1.6f, 0.4f, 6f, 0.2f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0f, 4f, 0.1f);
    private final NumberSetting thickness = new NumberSetting("Толщина", 0.07f, 0.01f, 0.3f, 0.01f);

    private float phase = 0f;
    private final float[] seeds = new float[12];

    public TimeWarp() {
        super("TimeWarp", Category.Render, "Кольца замедления времени вокруг игрока");
        getSettings().add(rings);
        getSettings().add(radius);
        getSettings().add(speed);
        getSettings().add(thickness);
    }

    @Override
    public void onEnable() {
        var random = ThreadLocalRandom.current();
        for (int i = 0; i < seeds.length; i++) seeds[i] = random.nextFloat();
        super.onEnable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        phase += 0.02f * speed.getValue();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        Vec3 pos = mc.player.getPosition(event.getTickDelta());

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        int n = (int) (float) rings.getValue();
        float r = radius.getValue();
        float th = thickness.getValue();
        int segments = 40;

        for (int ring = 0; ring < n; ring++) {
            float seed = seeds[ring % seeds.length];
            float dir = (ring % 2 == 0) ? 1f : -1f;
            float ringPhase = phase * dir * (0.5f + seed);
            float yOff = (seed - 0.5f) * 2.4f;
            float curR = r * (0.6f + 0.4f * seed);
            int alpha = (int) (150 * (0.5f + 0.5f * Math.sin(phase * 2f + seed * 6.28f)));

            matrices.pushPose();
            matrices.translate((float) (pos.x - cam.x), (float) (pos.y - cam.y + yOff), (float) (pos.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(ringPhase * 90f));
            matrices.mulPose(Axis.XP.rotationDegrees(70f + seed * 40f));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            for (int i = 0; i < segments; i++) {
                double a0 = i * Math.PI * 2 / segments;
                double a1 = (i + 1) * Math.PI * 2 / segments;
                float x0 = (float) Math.cos(a0) * curR;
                float z0 = (float) Math.sin(a0) * curR;
                float x1 = (float) Math.cos(a1) * curR;
                float z1 = (float) Math.sin(a1) * curR;

                buffer.addVertex(m, x0, -th, z0).setColor(100, 200, 255, alpha);
                buffer.addVertex(m, x0, th, z0).setColor(100, 200, 255, alpha);
                buffer.addVertex(m, x1, th, z1).setColor(100, 200, 255, alpha);
                buffer.addVertex(m, x1, -th, z1).setColor(100, 200, 255, alpha);
            }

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
