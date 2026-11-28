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

public class SpiralAura extends Module {

    private final NumberSetting turns = new NumberSetting("Витков", 3f, 1f, 8f, 0.5f);
    private final NumberSetting radius = new NumberSetting("Радиус", 1.2f, 0.4f, 4f, 0.1f);
    private final NumberSetting height = new NumberSetting("Высота", 2.4f, 0.8f, 8f, 0.2f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0f, 4f, 0.1f);
    private final NumberSetting size = new NumberSetting("Размер", 0.09f, 0.02f, 0.3f, 0.01f);

    private float angle;
    private final Random rnd = new Random();
    private final List<Float> phases = new ArrayList<>();

    public SpiralAura() {
        super("SpiralAura", Category.Render, "Двойная светящаяся спираль вокруг игрока");
        getSettings().add(turns);
        getSettings().add(radius);
        getSettings().add(height);
        getSettings().add(speed);
        getSettings().add(size);
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        angle += 0.04f * speed.getValue();
        while (phases.size() < 64) phases.add(rnd.nextFloat() * 6.28f);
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

        float h = height.getValue();
        float r = radius.getValue();
        float t = turns.getValue();
        float sz = size.getValue();
        int points = 64;

        for (int strand = 0; strand < 2; strand++) {
            float baseAng = angle + strand * 3.14159f;
            for (int i = 0; i < points; i++) {
                float frac = i / (float) (points - 1);
                float a = baseAng + frac * t * 6.28318f;
                float y = frac * h;
                float px = (float) (pos.x + Math.cos(a) * r - cam.x);
                float py = (float) (pos.y + y - cam.y);
                float pz = (float) (pos.z + Math.sin(a) * r - cam.z);

                matrices.pushPose();
                matrices.translate(px, py, pz);
                matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
                matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

                Matrix4f m = matrices.last().pose();
                BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                float fade = 0.35f + 0.65f * (float) Math.sin(frac * Math.PI);
                int alpha = (int) (220 * fade);
                int col = strand == 0 ? 255 : 170;
                buffer.addVertex(m, -sz, -sz, 0).setColor(col, 120, 255, alpha);
                buffer.addVertex(m, -sz, sz, 0).setColor(col, 120, 255, alpha);
                buffer.addVertex(m, sz, sz, 0).setColor(col, 120, 255, alpha);
                buffer.addVertex(m, sz, -sz, 0).setColor(col, 120, 255, alpha);
                BufferRenderer.drawWithGlobalProgram(buffer.build());
                matrices.popPose();
            }
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
