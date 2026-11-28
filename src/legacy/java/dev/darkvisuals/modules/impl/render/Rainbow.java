package dev.darkvisuals.modules.impl.render;

import dev.darkvisuals.compat.GlStateManager;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.math.Axis;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.awt.Color;

public class Rainbow extends Module {

    private static final Color[] RAINBOW_COLORS = {
            new Color(255, 0, 0),
            new Color(255, 127, 0),
            new Color(255, 255, 0),
            new Color(0, 200, 0),
            new Color(0, 150, 255),
            new Color(75, 0, 160),
            new Color(170, 0, 220)
    };

    private final NumberSetting radius =
            new NumberSetting("Радиус", 32f, 8f, 80f, 1f);
    private final NumberSetting thickness =
            new NumberSetting("Толщина полос", 1.2f, 0.2f, 4f, 0.1f);
    private final NumberSetting alpha =
            new NumberSetting("Прозрачность", 0.5f, 0f, 1f, 0.05f);
    private final NumberSetting distance =
            new NumberSetting("Дистанция", 18f, 0f, 64f, 1f);
    private final BooleanSetting onlyRain =
            new BooleanSetting("Только в дождь", false);

    public Rainbow() {
        super("Rainbow", Category.Render, "Радуга, висящая в небе рядом с игроком");
        getSettings().add(radius);
        getSettings().add(thickness);
        getSettings().add(alpha);
        getSettings().add(distance);
        getSettings().add(onlyRain);
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;
        if (onlyRain.getValue() && !mc.level.isRaining()) return;

        PoseStack matrices = event.getMatrices();
        Vec3 cam = mc.gameRenderer.getMainCamera().position();
        float yaw = mc.gameRenderer.getMainCamera().yRot();
        float pitch = mc.gameRenderer.getMainCamera().xRot();

        float rad = (float) Math.toRadians(yaw);
        double fwdX = -Math.sin(rad);
        double fwdZ = Math.cos(rad);

        float r = radius.getValue();
        Vec3 player = mc.player.getPosition(event.getTickDelta());
        Vec3 center = player.add(fwdX * distance.getValue(), r * 0.5, fwdZ * distance.getValue());

        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GlStateManager.SrcFactor.SRC_ALPHA, GlStateManager.DstFactor.ONE);
        RenderSystem.disableDepthTest();
        RenderSystem.depthMask(false);
        RenderSystem.disableCull();
        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);

        matrices.pushPose();
        matrices.translate((float) (center.x - cam.x), (float) (center.y - cam.y), (float) (center.z - cam.z));

        matrices.mulPose(Axis.YP.rotationDegrees(-yaw));
        matrices.mulPose(Axis.XP.rotationDegrees(pitch));

        drawArc(matrices.last().pose(), r);

        matrices.popPose();

        RenderSystem.enableCull();
        RenderSystem.depthMask(true);
        RenderSystem.enableDepthTest();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableBlend();
    }

    private void drawArc(Matrix4f matrix, float radius) {
        float th = thickness.getValue();
        float a = alpha.getValue();
        int segments = 56;

        for (int band = 0; band < RAINBOW_COLORS.length; band++) {
            float rIn = radius + band * th;
            float rOut = rIn + th * 0.92f;

            float bandFade = 0.35f + 0.65f * (float) Math.sin(Math.PI * (band + 0.5f) / RAINBOW_COLORS.length);
            int alpha = (int) (255 * a * bandFade);
            if (alpha <= 4) continue;

            Color c = RAINBOW_COLORS[band];
            BufferBuilder buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

            for (int i = 0; i < segments; i++) {
                double a0 = Math.PI * i / segments;
                double a1 = Math.PI * (i + 1) / segments;

                float x0i = (float) (Math.cos(a0) * rIn), y0i = (float) (Math.sin(a0) * rIn);
                float x1i = (float) (Math.cos(a1) * rIn), y1i = (float) (Math.sin(a1) * rIn);
                float x0o = (float) (Math.cos(a0) * rOut), y0o = (float) (Math.sin(a0) * rOut);
                float x1o = (float) (Math.cos(a1) * rOut), y1o = (float) (Math.sin(a1) * rOut);

                buffer.addVertex(matrix, x0i, y0i, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
                buffer.addVertex(matrix, x1i, y1i, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
                buffer.addVertex(matrix, x1o, y1o, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
                buffer.addVertex(matrix, x0o, y0o, 0).setColor(c.getRed(), c.getGreen(), c.getBlue(), alpha);
            }

            BufferRenderer.drawWithGlobalProgram(buffer.build());
        }
    }
}
