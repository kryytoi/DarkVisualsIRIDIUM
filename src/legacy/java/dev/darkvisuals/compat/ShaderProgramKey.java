package dev.darkvisuals.compat;

import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.ShaderDefines;
import com.mojang.blaze3d.vertex.VertexFormat;

public record ShaderProgramKey(Identifier configId,VertexFormat vertexFormat,ShaderDefines defines) {}
