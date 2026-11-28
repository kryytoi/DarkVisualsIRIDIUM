#version 150
#moj_import <minecraft:dynamictransforms.glsl>
#moj_import <minecraft:projection.glsl>
in vec3 Position;
#ifndef NO_COLOR
in vec4 Color;
#endif
#ifdef TEXTURED
in vec2 UV0;
out vec2 texCoord;
#endif
out vec4 vertexColor;
void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
#ifdef NO_COLOR
    vertexColor = ColorModulator;
#else
    vertexColor = Color * ColorModulator;
#endif
#ifdef TEXTURED
    texCoord = UV0;
#endif
}
