"""Mechanical API changes after Mercury; behavior changes stay in their Java files."""
from pathlib import Path

root=Path(__file__).resolve().parents[1]/'src/legacy/java'
replacements={
 'com.mojang.blaze3d.systems.RenderSystem':'dev.darkvisuals.compat.RenderSystem',
 'com.mojang.blaze3d.platform.GlStateManager':'dev.darkvisuals.compat.GlStateManager',
 'com.mojang.blaze3d.opengl.GlProgram':'dev.darkvisuals.compat.ShaderProgram',
 'net.minecraft.client.gl.ShaderProgramKeys':'dev.darkvisuals.compat.ShaderProgramKeys',
 'net.minecraft.client.gl.ShaderProgramKey':'dev.darkvisuals.compat.ShaderProgramKey',
 'net.minecraft.client.gl.GlUniform':'dev.darkvisuals.compat.GlUniform',
 'net.minecraft.client.gl.Framebuffer':'dev.darkvisuals.compat.Framebuffer',
 'net.minecraft.client.gl.SimpleFramebuffer':'dev.darkvisuals.compat.SimpleFramebuffer',
 'net.minecraft.client.render.BufferRenderer':'dev.darkvisuals.compat.BufferRenderer',
 'net.minecraft.client.render.VertexFormat':'com.mojang.blaze3d.vertex.VertexFormat',
 'net.minecraft.client.render.*':'dev.darkvisuals.compat.*',
 'net.minecraft.util.math.*':'net.minecraft.world.phys.*;\nimport net.minecraft.core.BlockPos;\nimport net.minecraft.util.Mth',
 'VertexFormat.DrawMode':'VertexFormat.Mode',
 'VertexFormat.Mode.DEBUG_LINE_STRIP':'VertexFormat.Mode.LINE_STRIP',
 'VertexFormat.Mode.DEBUG_LINES':'VertexFormat.Mode.DEBUG_LINES',
 '.getGameProfile().getName()':'.getGameProfile().name()',
 '.getUuid()':'.getUUID()',
 '.getPos()':'.position()',
 '.getContext().getMatrices()':'.getContext().pose()',
 'context.getMatrices()':'context.pose()',
 'drawContext.getMatrices()':'drawContext.pose()',
 'PlayerSkin.Model':'net.minecraft.world.entity.player.PlayerModelType',
 'GlProgram':'ShaderProgram',
}
for file in root.rglob('*.java'):
    if 'compat' in file.parts: continue
    old=file.read_text(encoding='utf-8'); text=old
    for before,after in replacements.items(): text=text.replace(before,after)
    if text!=old: file.write_text(text,encoding='utf-8')
print('Applied mechanical API updates')
