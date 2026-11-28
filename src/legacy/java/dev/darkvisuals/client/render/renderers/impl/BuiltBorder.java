package dev.darkvisuals.client.render.renderers.impl;
import com.mojang.blaze3d.vertex.VertexFormat;

import dev.darkvisuals.compat.ShaderProgramKey;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.ShaderDefines;
import dev.darkvisuals.compat.BufferRenderer;
import org.joml.Matrix4f;
import dev.darkvisuals.compat.ShaderProgram;
import dev.darkvisuals.compat.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import dev.darkvisuals.client.render.builders.states.QuadColorState;
import dev.darkvisuals.client.render.builders.states.QuadRadiusState;
import dev.darkvisuals.client.render.builders.states.SizeState;
import dev.darkvisuals.client.render.providers.ResourceProvider;
import dev.darkvisuals.client.render.renderers.IRenderer;

public record BuiltBorder(
        SizeState size,
        QuadRadiusState radius,
        QuadColorState color,
        float thickness,
        float internalSmoothness, float externalSmoothness
    ) implements IRenderer {

    private static final ShaderProgramKey RECTANGLE_SHADER_KEY = new ShaderProgramKey(ResourceProvider.getShaderIdentifier("border"), DefaultVertexFormat.POSITION_COLOR, ShaderDefines.EMPTY);

    @Override
    public void render(Matrix4f matrix, float x, float y, float z) {
        float width = this.size.width(), height = this.size.height();
        if (width <= 0f || height <= 0f) return;

        ShaderProgram shader = null;
        try {
            shader = RenderSystem.setShader(RECTANGLE_SHADER_KEY);
        } catch (Throwable ignored) {
        }
        if (shader == null) return;

        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.disableCull();

        if (shader.getUniform("Size") != null) shader.getUniform("Size").set(width, height);
        if (shader.getUniform("Radius") != null) shader.getUniform("Radius").set(this.radius.radius1(), this.radius.radius2(), this.radius.radius3(), this.radius.radius4());
        if (shader.getUniform("Thickness") != null) shader.getUniform("Thickness").set(thickness);
        if (shader.getUniform("Smoothness") != null) shader.getUniform("Smoothness").set(this.internalSmoothness, this.externalSmoothness);

        BufferBuilder builder = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
        builder.addVertex(matrix, x, y, z).setColor(this.color.color1());
        builder.addVertex(matrix, x, y + height, z).setColor(this.color.color2());
        builder.addVertex(matrix, x + width, y + height, z).setColor(this.color.color3());
        builder.addVertex(matrix, x + width, y, z).setColor(this.color.color4());
        BufferRenderer.drawWithGlobalProgram(builder.build());
        RenderSystem.enableCull();
        RenderSystem.disableBlend();
    }
}
