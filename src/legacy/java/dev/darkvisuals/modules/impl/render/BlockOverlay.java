package dev.darkvisuals.modules.impl.render;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.darkvisuals.client.managers.ThemeManager;
import dev.darkvisuals.client.events.impl.EventRender3D;
import dev.darkvisuals.modules.api.Category;
import dev.darkvisuals.modules.api.Module;
import dev.darkvisuals.modules.settings.impl.BooleanSetting;
import dev.darkvisuals.modules.settings.impl.NumberSetting;
import meteordevelopment.orbit.EventHandler;
import java.awt.Color;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.compat.*;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.lwjgl.opengl.GL11;
import org.joml.Matrix4f;
import dev.darkvisuals.compat.ShaderProgramKeys;
import dev.darkvisuals.client.util.perf.Perf;
import java.util.ArrayList;
import java.util.List;

public class BlockOverlay extends Module {

    private final NumberSetting lineWidth = new NumberSetting("setting.lineWidth", 2.0f, 1.0f, 5.0f, 0.1f);
    private final NumberSetting alpha = new NumberSetting("setting.alpha", 150, 0, 255, 1);

    private final BooleanSetting fill = new BooleanSetting("setting.fill", false, () -> true);
    private final NumberSetting fillAlpha = new NumberSetting("setting.fillAlpha", 50, 0, 255, 1, () -> fill.getValue());

    private final ThemeManager themeManager;

    public BlockOverlay() {
        super("BlockOverlay", Category.Render, I18n.get("module.blockoverlay.description"));
        getSettings().add(lineWidth);
        getSettings().add(alpha);
        getSettings().add(fill);
        getSettings().add(fillAlpha);

        this.themeManager = ThemeManager.getInstance();
    }

    @Override
    public void onDisable() {
        super.onDisable();
    }

    @EventHandler
    public void onRender3D(EventRender3D.Game event) {
        if (fullNullCheck()) return;
        try (var __ = Perf.scopeCpu("BlockOverlay.onRender3D")) {

            HitResult hitResult = mc.hitResult;
            if (hitResult == null || hitResult.getType() != HitResult.Type.BLOCK) return;

            BlockHitResult blockHitResult = (BlockHitResult) hitResult;
            BlockPos blockPos = blockHitResult.getBlockPos();

            Vec3 playerPos = mc.player.getPosition(event.getTickDelta());
            Vec3 blockCenter = Vec3.atCenterOf(blockPos);
            double distance = playerPos.distanceTo(blockCenter);

            if (distance > 100.0f) return;

            Color overlayColor = getOverlayColor();
            Color overlayColorSecondary = getOverlayColorSecondary();

            VoxelShape shape = mc.level.getBlockState(blockPos).getShape(mc.level, blockPos);

            if (shape.isEmpty()) {
                AABB blockBox = new AABB(blockPos).inflate(0.001);
                renderBlockOverlayDirect(event.getMatrices(), blockBox, overlayColor, overlayColorSecondary, event.getTickDelta());
                return;
            }

            List<AABB> boxes = new ArrayList<>();
            shape.forAllBoxes((minX, minY, minZ, maxX, maxY, maxZ) -> {
                boxes.add(new AABB(minX, minY, minZ, maxX, maxY, maxZ).move(blockPos).inflate(0.001));
            });

            for (AABB b : boxes) {
                renderBlockOverlayDirect(event.getMatrices(), b, overlayColor, overlayColorSecondary, event.getTickDelta());
            }
        }
    }

    private Color getOverlayColor() {

        Color themeColor = themeManager.getCurrentTheme().getBackgroundColor();
        return new Color(
                themeColor.getRed(),
                themeColor.getGreen(),
                themeColor.getBlue(),
                alpha.getValue().intValue()
        );
    }

    private Color getOverlayColorSecondary() {

        Color themeColorSecondary = themeManager.getCurrentTheme().getSecondaryBackgroundColor();
        return new Color(
                themeColorSecondary.getRed(),
                themeColorSecondary.getGreen(),
                themeColorSecondary.getBlue(),
                alpha.getValue().intValue()
        );
    }

    private void renderBlockOverlayDirect(PoseStack matrices, AABB box, Color overlayColor, Color overlayColorSecondary, float tickDelta) {

        RenderSystem.disableDepthTest();
        RenderSystem.enableBlend();
        RenderSystem.blendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);

        if (fill.getValue()) {
            Color fillColor = new Color(
                    overlayColor.getRed(),
                    overlayColor.getGreen(),
                    overlayColor.getBlue(),
                    fillAlpha.getValue().intValue()
            );
            Color fillColorSecondary = new Color(
                    overlayColorSecondary.getRed(),
                    overlayColorSecondary.getGreen(),
                    overlayColorSecondary.getBlue(),
                    fillAlpha.getValue().intValue()
            );
            renderBoxFillGradient(matrices, box, fillColor, fillColorSecondary);
        }

        Color outlineColor = new Color(
                overlayColor.getRed(),
                overlayColor.getGreen(),
                overlayColor.getBlue(),
                alpha.getValue().intValue()
        );
        Color outlineColorSecondary = new Color(
                overlayColorSecondary.getRed(),
                overlayColorSecondary.getGreen(),
                overlayColorSecondary.getBlue(),
                alpha.getValue().intValue()
        );
        renderBoxOutlineGradient(matrices, box, outlineColor, outlineColorSecondary, lineWidth.getValue().floatValue());

        RenderSystem.enableDepthTest();
        RenderSystem.disableBlend();
    }

    private void renderBoxFill(PoseStack matrices, AABB box, Color color) {
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        Matrix4f matrix = matrices.last().pose();
        Vec3 camera = mc.gameRenderer.getMainCamera().position();

        float minX = (float) (box.minX - camera.x);
        float minY = (float) (box.minY - camera.y);
        float minZ = (float) (box.minZ - camera.z);
        float maxX = (float) (box.maxX - camera.x);
        float maxY = (float) (box.maxY - camera.y);
        float maxZ = (float) (box.maxZ - camera.z);

        float r = color.getRed() / 255.0f;
        float g = color.getGreen() / 255.0f;
        float b = color.getBlue() / 255.0f;
        float a = color.getAlpha() / 255.0f;

        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);

        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }

    private void renderBoxOutline(PoseStack matrices, AABB box, Color color, float lineWidth) {
        Matrix4f matrix = matrices.last().pose();
        Vec3 camera = mc.gameRenderer.getMainCamera().position();

        Vec3 boxCenter = box.getCenter();
        double distance = camera.distanceTo(boxCenter);

        float adjustedLineWidth = Math.max(0.5f, lineWidth * (float)(10.0 / Math.max(distance, 1.0)));

        GL11.glLineWidth(adjustedLineWidth);

        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);

        float minX = (float) (box.minX - camera.x);
        float minY = (float) (box.minY - camera.y);
        float minZ = (float) (box.minZ - camera.z);
        float maxX = (float) (box.maxX - camera.x);
        float maxY = (float) (box.maxY - camera.y);
        float maxZ = (float) (box.maxZ - camera.z);

        float r = color.getRed() / 255.0f;
        float g = color.getGreen() / 255.0f;
        float b = color.getBlue() / 255.0f;
        float a = color.getAlpha() / 255.0f;

        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);

        buffer.addVertex(matrix, minX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r, g, b, a);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r, g, b, a);

        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }

    private void renderBoxFillGradient(PoseStack matrices, AABB box, Color startColor, Color endColor) {
        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);

        Matrix4f matrix = matrices.last().pose();
        Vec3 camera = mc.gameRenderer.getMainCamera().position();

        float minX = (float) (box.minX - camera.x);
        float minY = (float) (box.minY - camera.y);
        float minZ = (float) (box.minZ - camera.z);
        float maxX = (float) (box.maxX - camera.x);
        float maxY = (float) (box.maxY - camera.y);
        float maxZ = (float) (box.maxZ - camera.z);

        float r1 = startColor.getRed() / 255.0f;
        float g1 = startColor.getGreen() / 255.0f;
        float b1 = startColor.getBlue() / 255.0f;
        float a1 = startColor.getAlpha() / 255.0f;

        float r2 = endColor.getRed() / 255.0f;
        float g2 = endColor.getGreen() / 255.0f;
        float b2 = endColor.getBlue() / 255.0f;
        float a2 = endColor.getAlpha() / 255.0f;

        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r1, g1, b1, a1);

        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, minX, minY, minZ).setColor(r2, g2, b2, a2);

        buffer.addVertex(matrix, minX, minY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r1, g1, b1, a1);

        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r1, g1, b1, a1);

        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, minY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r1, g1, b1, a1);

        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r1, g1, b1, a1);

        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }

    private void renderBoxOutlineGradient(PoseStack matrices, AABB box, Color startColor, Color endColor, float lineWidth) {
        Matrix4f matrix = matrices.last().pose();
        Vec3 camera = mc.gameRenderer.getMainCamera().position();

        Vec3 boxCenter = box.getCenter();
        double distance = camera.distanceTo(boxCenter);

        float adjustedLineWidth = Math.max(0.5f, lineWidth * (float)(10.0 / Math.max(distance, 1.0)));

        GL11.glLineWidth(adjustedLineWidth);

        Tesselator tessellator = Tesselator.getInstance();
        BufferBuilder buffer = tessellator.begin(VertexFormat.Mode.DEBUG_LINES, DefaultVertexFormat.POSITION_COLOR);

        float minX = (float) (box.minX - camera.x);
        float minY = (float) (box.minY - camera.y);
        float minZ = (float) (box.minZ - camera.z);
        float maxX = (float) (box.maxX - camera.x);
        float maxY = (float) (box.maxY - camera.y);
        float maxZ = (float) (box.maxZ - camera.z);

        float r1 = startColor.getRed() / 255.0f;
        float g1 = startColor.getGreen() / 255.0f;
        float b1 = startColor.getBlue() / 255.0f;
        float a1 = startColor.getAlpha() / 255.0f;

        float r2 = endColor.getRed() / 255.0f;
        float g2 = endColor.getGreen() / 255.0f;
        float b2 = endColor.getBlue() / 255.0f;
        float a2 = endColor.getAlpha() / 255.0f;

        buffer.addVertex(matrix, minX, minY, minZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, minY, minZ).setColor(r1, g1, b1, a1);

        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r1, g1, b1, a1);

        buffer.addVertex(matrix, minX, minY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, maxY, minZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, minX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, minX, maxY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, minY, maxZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, maxY, maxZ).setColor(r1, g1, b1, a1);
        buffer.addVertex(matrix, maxX, minY, minZ).setColor(r2, g2, b2, a2);
        buffer.addVertex(matrix, maxX, maxY, minZ).setColor(r1, g1, b1, a1);

        RenderSystem.setShader(ShaderProgramKeys.POSITION_COLOR);
        BufferRenderer.drawWithGlobalProgram(buffer.build());
    }
}
