package dev.darkvisuals.client.render.renderers.impl;
import com.mojang.blaze3d.vertex.VertexFormat;

import net.minecraft.client.Minecraft;
import dev.darkvisuals.compat.ShaderProgramKey;
import dev.darkvisuals.compat.BufferRenderer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.ShaderDefines;
import org.joml.Matrix4f;

import com.google.common.base.Supplier;
import com.google.common.base.Suppliers;
import dev.darkvisuals.compat.ShaderProgram;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.render.builders.states.QuadColorState;
import dev.darkvisuals.client.render.builders.states.QuadRadiusState;
import dev.darkvisuals.client.render.builders.states.SizeState;
import dev.darkvisuals.client.render.providers.ResourceProvider;
import dev.darkvisuals.client.render.renderers.IRenderer;

public record BuiltLiquidGlass(
        SizeState size,
        QuadRadiusState radius,
        QuadColorState color,
        float[] cutSizes,
        float distortion,
        float waveSize,
        float edgeLight,
        float shine,
        float blurRadius,
        float alpha,
        float blob2X, float blob2Y, float blob2Width, float blob2Height,
        float mergeRadius,
        boolean merge
    ) implements IRenderer {

    private static final ShaderProgramKey GLASS_SHADER_KEY = new ShaderProgramKey(ResourceProvider.getShaderIdentifier("glass"), DefaultVertexFormat.POSITION_COLOR, ShaderDefines.EMPTY);
    private static final Supplier<TextureTarget> TEMP_FBO_SUPPLIER = Suppliers.memoize(() -> new TextureTarget("Dark Iridium legacy blur", 1920, 1024, false));

    private static final float[] NO_CUTS = {0f, 0f, 0f, 0f};

    @Override
    public void render(Matrix4f matrix, float x, float y, float z) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.getMainRenderTarget() == null) return;
        RenderTarget main = client.getMainRenderTarget();
        if (main.width <= 0 || main.height <= 0) return;

        float width = Math.max(this.size.width(), 1f);
        float height = Math.max(this.size.height(), 1f);

        float pad = 12f;
        float drawX = x - pad;
        float drawY = y - pad;
        float drawW = width + pad * 2f;
        float drawH = height + pad * 2f;
        if (this.merge) {
            float mPad = Math.max(12f, this.mergeRadius);
            drawX = Math.min(x, this.blob2X) - mPad;
            drawY = Math.min(y, this.blob2Y) - mPad;
            float right = Math.max(x + width, this.blob2X + this.blob2Width) + mPad;
            float bottom = Math.max(y + height, this.blob2Y + this.blob2Height) + mPad;
            drawW = right - drawX;
            drawH = bottom - drawY;
        }

        try {
            TextureTarget fbo = TEMP_FBO_SUPPLIER.get();
            if (fbo == null) return;
            if (fbo.width != main.width || fbo.height != main.height) {
                fbo.resize(main.width, main.height);
            }

            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.disableCull();
            com.mojang.blaze3d.systems.RenderSystem.getDevice().createCommandEncoder().copyTextureToTexture(main.getColorTexture(), fbo.getColorTexture(), 0, 0, 0, 0, 0, main.width, main.height);
            RenderSystem.setShaderTexture(0, fbo.getColorTextureView());

            float guiScale = (float) client.getWindow().getGuiScale();
            float screenWidth = client.getWindow().getGuiScaledWidth();
            float screenHeight = client.getWindow().getGuiScaledHeight();

            float[] cuts = this.cutSizes == null || this.cutSizes.length < 4 ? NO_CUTS : this.cutSizes;
            float[] radii = {
                    this.radius.radius1(), this.radius.radius2(), this.radius.radius3(), this.radius.radius4()
            };

            int tint = this.color.color1();
            float tintA = ((tint >> 24) & 0xFF) / 255.0f;
            float tintR = ((tint >> 16) & 0xFF) / 255.0f;
            float tintG = ((tint >> 8) & 0xFF) / 255.0f;
            float tintB = (tint & 0xFF) / 255.0f;

            ShaderProgram shader = RenderSystem.setShader(GLASS_SHADER_KEY);
            if (shader != null) {
                if (shader.getUniform("Rect") != null) shader.getUniform("Rect").set(drawX, drawY, drawW, drawH);
                if (shader.getUniform("Screen") != null) shader.getUniform("Screen").set(screenWidth, screenHeight, guiScale, Math.max(0f, Math.min(1f, this.alpha)));
                if (shader.getUniform("Radius") != null) shader.getUniform("Radius").set(radii[0], radii[1], radii[2], radii[3]);
                if (shader.getUniform("Cuts") != null) shader.getUniform("Cuts").set(cuts[0], cuts[1], cuts[2], cuts[3]);
                if (shader.getUniform("Tint") != null) shader.getUniform("Tint").set(tintR, tintG, tintB, tintA);
                if (shader.getUniform("Glass") != null) shader.getUniform("Glass").set(
                        Math.max(0f, this.distortion),
                        Math.max(0f, this.waveSize),
                        Math.max(0f, this.edgeLight),
                        Math.max(0f, this.shine));
                if (shader.getUniform("Blob0") != null) shader.getUniform("Blob0").set(x, y, width, height);
                if (shader.getUniform("Blob1") != null) shader.getUniform("Blob1").set(this.blob2X, this.blob2Y, this.blob2Width, this.blob2Height);
                if (shader.getUniform("Blobs") != null) shader.getUniform("Blobs").set(this.merge ? 2f : 1f, Math.max(0f, this.mergeRadius));
                if (shader.getUniform("BlurRadius") != null) shader.getUniform("BlurRadius").set(Math.max(0f, this.blurRadius));

                BufferBuilder builder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                builder.addVertex(matrix, drawX, drawY, z).setColor(-1);
                builder.addVertex(matrix, drawX, drawY + drawH, z).setColor(-1);
                builder.addVertex(matrix, drawX + drawW, drawY + drawH, z).setColor(-1);
                builder.addVertex(matrix, drawX + drawW, drawY, z).setColor(-1);
                BufferRenderer.drawWithGlobalProgram(builder.build());
            }

            RenderSystem.setShaderTexture(0, 0);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        } catch (Throwable ignored) {
        }
    }
}
