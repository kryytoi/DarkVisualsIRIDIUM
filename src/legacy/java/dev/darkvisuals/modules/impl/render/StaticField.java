package dev.darkvisuals.modules.impl.render;
import com.mojang.blaze3d.vertex.VertexFormat;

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
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.*;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class StaticField extends Module {

    private final NumberSetting size = new NumberSetting("Размер", 3f, 1f, 10f, 0.5f);
    private final NumberSetting speed = new NumberSetting("Скорость мерцания", 1f, 0.1f, 4f, 0.1f);

    private long t = 0;

    public StaticField() {
        super("StaticField", Category.Render, "Мерцающее статическое поле под игроком");
        getSettings().add(size);
        getSettings().add(speed);
    }

    @EventHandler
    public void onTick(EventTick event) {
        t = System.currentTimeMillis();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        Vec3 pos = mc.player.getPosition(event.getTickDelta());
        float time = t / 1000f * speed.getValue();

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        float s = size.getValue();
        int grid = 8;
        Matrix4f m = matrices.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        for (int i = 0; i < grid; i++) {
            for (int j = 0; j < grid; j++) {
                float x0 = (float) (pos.x - s + (i * 2f * s) / grid - cam.x);
                float z0 = (float) (pos.z - s + (j * 2f * s) / grid - cam.z);
                float step = 2f * s / grid;
                float flick = (float) Math.sin(time * 8f + i * 2.1f + j * 1.3f);
                if (flick < 0.6f) continue;
                int alpha = (int) (120 * flick);
                buffer.addVertex(m, x0, 0.02f, z0).setColor(180, 180, 200, alpha);
                buffer.addVertex(m, x0, 0.02f, z0 + step).setColor(180, 180, 200, alpha);
                buffer.addVertex(m, x0 + step, 0.02f, z0 + step).setColor(180, 180, 200, alpha);
                buffer.addVertex(m, x0 + step, 0.02f, z0).setColor(180, 180, 200, alpha);
            }
        }

        BufferRenderer.drawWithGlobalProgram(buffer.build());

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }
}
