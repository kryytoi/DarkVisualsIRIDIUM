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

public class InkSplash extends Module {

    private final NumberSetting density = new NumberSetting("Плотность", 14f, 2f, 50f, 2f);
    private final NumberSetting speed = new NumberSetting("Скорость", 1f, 0.2f, 4f, 0.1f);
    private final NumberSetting size = new NumberSetting("Размер", 0.14f, 0.03f, 0.6f, 0.02f);
    private final NumberSetting lifespan = new NumberSetting("Жизнь (сек)", 1.2f, 0.2f, 4f, 0.1f);

    private static final class Drop {
        double x, y, z, vx, vy, vz;
        long born;
        float sizeMul;
    }

    private final List<Drop> drops = new ArrayList<>();
    private final Random rnd = new Random();
    private double prevX, prevZ;

    public InkSplash() {
        super("InkSplash", Category.Render, "Чернильные брызги от игрока при движении");
        getSettings().add(density);
        getSettings().add(speed);
        getSettings().add(size);
        getSettings().add(lifespan);
    }

    @Override
    public void onDisable() {
        drops.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        double cx = mc.player.getX(), cz = mc.player.getZ();
        double dx = cx - prevX, dz = cz - prevZ;
        double speedSq = dx * dx + dz * dz;

        if (speedSq > 0.002) {
            int count = (int) Math.min(density.getValue(), speedSq * 60);
            for (int i = 0; i < count; i++) {
                Drop d = new Drop();
                d.x = cx + (rnd.nextDouble() - 0.5) * 0.6;
                d.y = mc.player.getY() + 0.1;
                d.z = cz + (rnd.nextDouble() - 0.5) * 0.6;
                d.vx = -dx * 0.8 + (rnd.nextDouble() - 0.5) * 0.3;
                d.vy = rnd.nextDouble() * 0.25;
                d.vz = -dz * 0.8 + (rnd.nextDouble() - 0.5) * 0.3;
                d.born = System.currentTimeMillis();
                d.sizeMul = 0.5f + rnd.nextFloat() * 0.8f;
                drops.add(d);
            }
        }

        prevX = cx;
        prevZ = cz;

        long lifeMs = (long) (lifespan.getValue() * 1000L);
        long now = System.currentTimeMillis();
        drops.removeIf(d -> now - d.born > lifeMs);

        for (Drop d : drops) {
            d.x += d.vx * speed.getValue() * 0.5;
            d.y += d.vy * speed.getValue() * 0.5;
            d.z += d.vz * speed.getValue() * 0.5;
            d.vy -= 0.02 * speed.getValue();
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (drops.isEmpty() || fullNullCheck()) return;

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

        for (Drop d : drops) {
            float age = (now - d.born) / (float) lifeMs;
            if (age >= 1f) continue;
            float fade = 1f - age;
            float sz = baseSize * d.sizeMul * fade;

            matrices.pushPose();
            matrices.translate((float) (d.x - cam.x), (float) (d.y - cam.y), (float) (d.z - cam.z));
            matrices.mulPose(Axis.YP.rotationDegrees(-mc.gameRenderer.getMainCamera().yRot()));
            matrices.mulPose(Axis.XP.rotationDegrees(mc.gameRenderer.getMainCamera().xRot()));

            Matrix4f m = matrices.last().pose();
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            int alpha = (int) (220 * fade);
            buffer.addVertex(m, -sz, -sz, 0).setColor(20, 15, 40, alpha);
            buffer.addVertex(m, -sz, sz, 0).setColor(20, 15, 40, alpha);
            buffer.addVertex(m, sz, sz, 0).setColor(20, 15, 40, alpha);
            buffer.addVertex(m, sz, -sz, 0).setColor(20, 15, 40, alpha);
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
