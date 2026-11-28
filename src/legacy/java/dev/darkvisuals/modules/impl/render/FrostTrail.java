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

public class FrostTrail extends Module {

    private final NumberSetting density = new NumberSetting("Плотность", 20f, 4f, 60f, 4f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0.2f, 4f, 0.1f);
    private final NumberSetting size = new NumberSetting("Размер", 0.2f, 0.04f, 0.7f, 0.02f);
    private final NumberSetting lifespan = new NumberSetting("Жизнь (сек)", 1.1f, 0.2f, 4f, 0.1f);

    private static final class Frost {
        double x, y, z;
        long born;
        float spin;
    }

    private final Deque<Frost> crystals = new ArrayDeque<>();
    private final Random rnd = new Random();
    private int tickCounter = 0;

    public FrostTrail() {
        super("FrostTrail", Category.Render, "Ледяной след с морозными кристаллами");
        getSettings().add(density);
        getSettings().add(speed);
        getSettings().add(size);
        getSettings().add(lifespan);
    }

    @Override
    public void onDisable() {
        crystals.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        tickCounter++;
        if (tickCounter % 3 == 0) {
            int count = 1 + (int) (density.getValue() / 14f);
            for (int i = 0; i < count; i++) {
                Frost f = new Frost();
                f.x = mc.player.getX() + (rnd.nextDouble() - 0.5) * 1.1;
                f.y = mc.player.getY() + 0.1 + rnd.nextDouble() * 0.6;
                f.z = mc.player.getZ() + (rnd.nextDouble() - 0.5) * 1.1;
                f.born = System.currentTimeMillis();
                f.spin = rnd.nextFloat() * 360f;
                crystals.addLast(f);
            }
        }

        long lifeMs = (long) (lifespan.getValue() * 1000L);
        long now = System.currentTimeMillis();
        while (!crystals.isEmpty() && now - crystals.peekFirst().born > lifeMs) crystals.pollFirst();
        while (crystals.size() > density.getValue()) crystals.pollFirst();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (crystals.isEmpty() || fullNullCheck()) return;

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

        for (Frost f : crystals) {
            float age = (now - f.born) / (float) lifeMs;
            if (age >= 1f) continue;
            float fade = 1f - age;
            float pulse = 0.85f + 0.15f * (float) Math.sin(age * 10f + f.spin);
            float sz = baseSize * fade * pulse;

            matrices.pushPose();
            matrices.translate((float) (f.x - cam.x), (float) (f.y - cam.y), (float) (f.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(f.spin + age * 60f * speed.getValue()));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int alpha = (int) (230 * fade);

            buffer.addVertex(m, 0, -sz, 0).setColor(140, 220, 255, alpha);
            buffer.addVertex(m, -sz, 0, 0).setColor(140, 220, 255, alpha);
            buffer.addVertex(m, 0, sz, 0).setColor(140, 220, 255, alpha);
            buffer.addVertex(m, sz, 0, 0).setColor(140, 220, 255, alpha);
            buffer.addVertex(m, -sz, 0, 0).setColor(200, 240, 255, alpha);
            buffer.addVertex(m, 0, 0, -sz).setColor(200, 240, 255, alpha);
            buffer.addVertex(m, sz, 0, 0).setColor(200, 240, 255, alpha);
            buffer.addVertex(m, 0, 0, sz).setColor(200, 240, 255, alpha);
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
