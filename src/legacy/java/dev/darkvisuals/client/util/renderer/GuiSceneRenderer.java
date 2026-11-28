package dev.darkvisuals.client.util.renderer;

import com.mojang.blaze3d.ProjectionType;
import com.mojang.blaze3d.platform.Lighting;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.lwjgl.opengl.GL11;

import java.util.function.Consumer;

/** An isolated, perspective 3D viewport. Does not require a Minecraft world. */
public final class GuiSceneRenderer {
    private GuiSceneRenderer() {}

    public static void render(GuiGraphics context, int x, int y, int width, int height,
                              Matrix4f projection, Matrix4f view, Consumer<PoseStack> draw) {
        if (width <= 0 || height <= 0) return;
        
        Minecraft client = Minecraft.getInstance();

        float sx = client.getWindow().getWidth() / (float) context.guiWidth();
        float sy = client.getWindow().getHeight() / (float) context.guiHeight();
        int left = Math.round(x * sx);
        int bottom = client.getWindow().getHeight() - Math.round((y + height) * sy);
        int physicalWidth = Math.max(1, Math.round((x + width) * sx) - left);
        int physicalHeight = Math.max(1, Math.round(height * sy));

        try (RenderStateGuard ignored = new RenderStateGuard()) {
            context.enableScissor(x, y, x + width, y + height);
            RenderSystem.getModelViewStack().pushMatrix().identity();
            try {
                RenderSystem.viewport(left, bottom, physicalWidth, physicalHeight);
                RenderSystem.setProjectionMatrix(projection, ProjectionType.PERSPECTIVE);

                RenderSystem.setShaderColor(1f, 1f, 1f, 1f);
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(GL11.GL_LEQUAL);
                RenderSystem.depthMask(true);
                RenderSystem.disableCull();
                RenderSystem.disableBlend();
                RenderSystem.clearDepth(1.0);
                RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT);

                PoseStack matrices = new PoseStack();
                matrices.mulPose(view);
                matrices.last().normal().set(new Matrix3f(view));
                draw.accept(matrices);
            } finally {
                // No scene depth may leak into buttons/text drawn after the viewport.
                RenderSystem.depthMask(true);
                RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT);
                RenderSystem.resetProjection();

                RenderSystem.getModelViewStack().popMatrix();
                context.disableScissor();

            }
        }
    }
}
