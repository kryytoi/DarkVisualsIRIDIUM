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
import dev.darkvisuals.modules.settings.impl.StringSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.*;

public class Portal extends Module {

    private final NumberSetting distance = new NumberSetting("Дистанция", 1f, 1f, 6f, 0.5f);
    private final StringSetting command = new StringSetting("Команда", "spawn", false);

    private BlockPos portalPos = null;
    private float portalYaw = 0f;
    private long lastUse = 0L;

    public Portal() {
        super("Portal", Category.Render, I18n.get("module.portal.description"));
        getSettings().add(distance);
        getSettings().add(command);
    }

    @Override
    public void onDisable() {
        portalPos = null;
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (fullNullCheck()) return;
        if (mc.player == null) return;

        if (portalPos == null) {
            Vec3 look = mc.player.getLookAngle();
            double dx = look.x * distance.getValue();
            double dz = look.z * distance.getValue();

            double horizontal = Math.sqrt(dx * dx + dz * dz);
            if (horizontal > 1e-6) {
                dx = dx / horizontal * distance.getValue();
                dz = dz / horizontal * distance.getValue();
            }

            Vec3 spawn = mc.player.position().add(dx, 0, dz);
            portalPos = BlockPos.containing(spawn.x(), mc.player.getY(), spawn.z());
            portalYaw = mc.player.getYRot();
        }

        if (mc.player.blockPosition().equals(portalPos)) {
            if (System.currentTimeMillis() - lastUse > 1500L) {
                lastUse = System.currentTimeMillis();
                executeCommand();
            }
        }
    }

    private void executeCommand() {
        String cmd = command.getValue();
        if (cmd == null || cmd.isEmpty()) return;
        if (mc.player.connection == null) return;
        String text = cmd.trim();
        if (text.startsWith("/")) text = text.substring(1);
        if (text.isEmpty()) return;
        mc.player.connection.sendCommand(text);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (portalPos == null || fullNullCheck()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        double x = portalPos.getX() + 0.5 - cam.x;
        double y = portalPos.getY() - cam.y;
        double z = portalPos.getZ() + 0.5 - cam.z;

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        matrices.pushPose();
        matrices.translate((float) x, (float) y, (float) z);

        matrices.mulPose(Axis.YP.rotationDegrees(-portalYaw));

        float t = System.currentTimeMillis() / 1000f;
        Color c = new Color(138, 43, 226);
        drawPortal(matrices, t, c, 1f);
        drawPortal(matrices, t * 1.3f + 1.7f, c, 0.4f);

        matrices.popPose();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private void drawPortal(PoseStack matrices, float time, Color c, float intensity) {
        Matrix4f matrix = matrices.last().pose();
        BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        int segments = 24;
        float height = 2f;
        float halfW = 0.45f + 0.05f * (float) Math.sin(time * 2f);

        int alpha = (int) (140 * intensity);
        for (int i = 0; i < segments; i++) {
            float y0 = height * i / segments;
            float y1 = height * (i + 1) / segments;
            float w0 = halfW * (1f - y0 / height * 0.35f);
            float w1 = halfW * (1f - y1 / height * 0.35f);
            float wave = 0.06f * (float) Math.sin(time * 3f + i * 0.9f);

            buffer.addVertex(matrix, -w0 + wave, y0, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix,  w0 + wave, y0, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix,  w1 - wave, y1, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            buffer.addVertex(matrix, -w1 - wave, y1, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
        }

        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }

    @SuppressWarnings("unused")
    private Direction facing() {
        return mc.player.getDirection();
    }
}
