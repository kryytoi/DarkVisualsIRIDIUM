#version 150

#moj_import <darkvisuals:common.glsl>

in vec3 Position;  
in vec4 Color;

layout(std140) uniform ModelViewMatData { mat4 ModelViewMat; };
layout(std140) uniform ProjMatData { mat4 ProjMat; };

out vec2 FragCoord;
out vec2 TexCoord;
out vec4 FragColor;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    FragCoord = rvertexcoord(gl_VertexID);
    TexCoord = gl_Position.xy * 0.5 + 0.5;
    FragColor = Color;
}