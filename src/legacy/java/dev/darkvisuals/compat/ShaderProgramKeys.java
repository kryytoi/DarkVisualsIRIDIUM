package dev.darkvisuals.compat;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import net.minecraft.resources.Identifier;
import net.minecraft.client.renderer.ShaderDefines;

public final class ShaderProgramKeys {
    public static final ShaderProgramKey POSITION_COLOR=new ShaderProgramKey(Identifier.withDefaultNamespace("position_color"),DefaultVertexFormat.POSITION_COLOR,ShaderDefines.EMPTY);
    public static final ShaderProgramKey POSITION_TEX_COLOR=new ShaderProgramKey(Identifier.withDefaultNamespace("position_tex_color"),DefaultVertexFormat.POSITION_TEX_COLOR,ShaderDefines.EMPTY);
    public static final ShaderProgramKey POSITION_TEX=new ShaderProgramKey(Identifier.withDefaultNamespace("position_tex"),DefaultVertexFormat.POSITION_TEX,ShaderDefines.EMPTY);
    public static final ShaderProgramKey RENDERTYPE_LINES=new ShaderProgramKey(Identifier.withDefaultNamespace("rendertype_lines"),DefaultVertexFormat.POSITION_COLOR_NORMAL,ShaderDefines.EMPTY);
}
