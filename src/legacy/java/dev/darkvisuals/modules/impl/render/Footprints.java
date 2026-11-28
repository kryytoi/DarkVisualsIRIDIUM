package dev.darkvisuals.modules.impl.render;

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
import dev.darkvisuals.modules.settings.impl.ColorSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

public class Footprints extends Module {

    private static final long PRINT_TTL_MS = 4000L;
    private static final float STEP_DISTANCE = 0.55f;

    private final NumberSetting lifetime =
            new NumberSetting("Длительность", 4f, 1f, 10f, 0.5f);
    private final NumberSetting size =
            new NumberSetting("Размер", 0.22f, 0.1f, 0.5f, 0.01f);
    private final NumberSetting maxPrints =
            new NumberSetting("Максимум", 60f, 10f, 200f, 10f);
    private final ColorSetting color =
            new ColorSetting("Цвет", new Color(90, 70, 50, 255).getRGB());

    private static final class Footprint {
        final Vec3 pos;
        final float yaw;
        final long birth;
        final float side;

        Footprint(Vec3 pos, float yaw, float side) {
            this.pos = pos;
            this.yaw = yaw;
            this.birth = System.currentTimeMillis();
            this.side = side;
        }
    }

    private final List<Footprint> prints = new ArrayList<>();
    private double stepAccum = 0.0;
    private float nextSide = 1f;

    public Footprints() {
        super("Footprints", Category.Render, "Следы на земле при ходьбе");
        getSettings().add(lifetime);
        getSettings().add(size);
        getSettings().add(maxPrints);
        getSettings().add(color);
    }

    @Override
    public void onDisable() {
        prints.clear();
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;

        long ttlMs = (long) (lifetime.getValue() * 1000L);
        long now = System.currentTimeMillis();

        Iterator<Footprint> it = prints.iterator();
        while (it.hasNext()) {
            if (now - it.next().birth >= ttlMs) it.remove();
        }

        if (!mc.player.onGround()) {
            stepAccum = 0.0;
            return;
        }

        Vec3 vel = mc.player.getDeltaMovement();
        double horizontalSpeed = Math.sqrt(vel.x * vel.x + vel.z * vel.z);
        if (horizontalSpeed < 0.08) {
            stepAccum = 0.0;
            return;
        }

        stepAccum += horizontalSpeed;
        if (stepAccum < STEP_DISTANCE) return;
        stepAccum = 0.0;

        float yawRad = (float) Math.toRadians(mc.player.getYRot());
        float side = nextSide;
        nextSide = -nextSide;

        double behind = 0.1;
        double lateral = 0.14;
        double x = mc.player.getX() + Math.cos(yawRad) * behind - Math.sin(yawRad) * lateral * side;
        double z = mc.player.getZ() - Math.sin(yawRad) * behind - Math.cos(yawRad) * lateral * side;

        BlockPos feet = BlockPos.containing(x, mc.player.getY() - 0.1, z);
        double surfaceY = mc.player.getY() - 0.02;
        if (!mc.level.getBlockState(feet).isAir()) {
            surfaceY = feet.getY() + 1.02;
        }

        prints.add(new Footprint(new Vec3(x, surfaceY, z), mc.player.getYRot(), side));
        while (prints.size() > (int) (float) maxPrints.getValue()) {
            prints.remove(0);
        }
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (prints.isEmpty()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        long now = System.currentTimeMillis();
        long ttlMs = (long) (lifetime.getValue() * 1000L);
        Color c = color.getColor();

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.enableDepthTest();
        RenderSystem.depthFunc(org.lwjgl.opengl.GL11.GL_LEQUAL);
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        float half = size.getValue();

        for (Footprint print : prints) {
            float lifeT = (now - print.birth) / (float) ttlMs;
            float fadeIn = Mth.clamp(lifeT / 0.1f, 0f, 1f);
            float fadeOut = Mth.clamp((1f - lifeT) / 0.35f, 0f, 1f);
            int alpha = (int) (150 * fadeIn * fadeOut);
            if (alpha <= 3) continue;

            matrices.pushPose();
            matrices.translate((float) (print.pos.x - cam.x), (float) (print.pos.y - cam.y), (float) (print.pos.z - cam.z));
            matrices.mulPose(com.mojang.math.Axis.YP.rotationDegrees(-print.yaw));

            Matrix4f matrix = matrices.last().pose();

            float len = half * 1.5f;
            float wid = half * 0.6f;
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
            buffer.addVertex(matrix, -len / 2f, 0f, -wid / 2f).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, -len / 2f, 0f, wid / 2f).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, len / 2f, 0f, wid / 2f).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, len / 2f, 0f, -wid / 2f).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            BufferRenderer.drawWithGlobalProgram(buffer.build());

            matrices.popPose();
        }

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }
}
