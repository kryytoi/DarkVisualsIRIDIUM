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

public class ShadowClones extends Module {

    private final NumberSetting max = new NumberSetting("Количество клонов", 3f, 1f, 8f, 1f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0.2f, 3f, 0.1f);
    private final NumberSetting radius = new NumberSetting("Радиус", 2f, 0.5f, 6f, 0.25f);
    private final NumberSetting lifespan = new NumberSetting("Жизнь (сек)", 2f, 0.5f, 6f, 0.25f);

    private static final class Clone {
        double x, y, z;
        long born;
    }

    private final List<Clone> clones = new ArrayList<>();
    private final Random rnd = new Random();
    private long lastSpawn = 0L;

    public ShadowClones() {
        super("ShadowClones", Category.Render, "Тёмные копии игрока рядом");
        getSettings().add(max);
        getSettings().add(speed);
        getSettings().add(radius);
        getSettings().add(lifespan);
    }

    @Override
    public void onDisable() {
        clones.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        long now = System.currentTimeMillis();
        long lifeMs = (long) (lifespan.getValue() * 1000L);
        clones.removeIf(c -> now - c.born > lifeMs);

        long interval = (long) (600L / speed.getValue());
        if (clones.size() < max.getValue() && now - lastSpawn > interval) {
            lastSpawn = now;
            Clone c = new Clone();
            float a = rnd.nextFloat() * 6.28318f;
            c.x = mc.player.getX() + Math.cos(a) * radius.getValue();
            c.z = mc.player.getZ() + Math.sin(a) * radius.getValue();
            c.y = mc.player.getY();
            c.born = now;
            clones.add(c);
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (clones.isEmpty() || fullNullCheck()) return;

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

        for (Clone c : clones) {
            float age = (now - c.born) / (float) lifeMs;
            if (age >= 1f) continue;
            float fade = 1f - age;

            matrices.pushPose();
            matrices.translate((float) (c.x - cam.x), (float) (c.y - cam.y), (float) (c.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int alpha = (int) (140 * fade);
            float w = 0.3f, h = 1.8f;
            buffer.addVertex(m, -w, 0, 0).setColor(30, 0, 50, alpha);
            buffer.addVertex(m, -w, h, 0).setColor(30, 0, 50, alpha);
            buffer.addVertex(m, w, h, 0).setColor(30, 0, 50, alpha);
            buffer.addVertex(m, w, 0, 0).setColor(30, 0, 50, alpha);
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
