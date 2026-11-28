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

public record BuiltBlur(
        SizeState size,
        QuadRadiusState radius,
        QuadColorState color,
        float smoothness,
        float blurRadius
    ) implements IRenderer {

	private static final ShaderProgramKey BLUR_SHADER_KEY = new ShaderProgramKey(ResourceProvider.getShaderIdentifier("blur"), DefaultVertexFormat.POSITION_COLOR, ShaderDefines.EMPTY);
    private static final Supplier<TextureTarget> TEMP_FBO_SUPPLIER = Suppliers.memoize(() -> new TextureTarget("Dark Iridium legacy blur", 1920, 1024, false));

    @Override
    public void render(Matrix4f matrix, float x, float y, float z) {
        Minecraft client = Minecraft.getInstance();
        if (client == null) return;
        RenderTarget main = client.getMainRenderTarget();
        if (main == null) return;
        if (main.width <= 0 || main.height <= 0) return;

        float width = this.size.width(), height = this.size.height();
        if (width <= 0 || height <= 0) return;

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

            ShaderProgram shader = RenderSystem.setShader(BLUR_SHADER_KEY);
            if (shader != null) {
                if (shader.getUniform("Size") != null) shader.getUniform("Size").set(width, height);
                if (shader.getUniform("Radius") != null) shader.getUniform("Radius").set(this.radius.radius1(), this.radius.radius2(), this.radius.radius3(), this.radius.radius4());
                if (shader.getUniform("Smoothness") != null) shader.getUniform("Smoothness").set(this.smoothness);
                if (shader.getUniform("BlurRadius") != null) shader.getUniform("BlurRadius").set(this.blurRadius);

                BufferBuilder builder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
                builder.addVertex(matrix, x, y, z).setColor(this.color.color1());
                builder.addVertex(matrix, x, y + height, z).setColor(this.color.color2());
                builder.addVertex(matrix, x + width, y + height, z).setColor(this.color.color3());
                builder.addVertex(matrix, x + width, y, z).setColor(this.color.color4());
                BufferRenderer.drawWithGlobalProgram(builder.build());
            }
            RenderSystem.setShaderTexture(0, 0);
            RenderSystem.enableCull();
            RenderSystem.disableBlend();
        } catch (Throwable ignored) {
        }
    }
}
