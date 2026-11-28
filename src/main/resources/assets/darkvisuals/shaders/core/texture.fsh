#version 150

#moj_import <darkvisuals:common.glsl>

in vec2 FragCoord;  
in vec2 TexCoord;
in vec4 FragColor;

uniform sampler2D Sampler0;
layout(std140) uniform SizeData { vec2 Size; };  
layout(std140) uniform RadiusData { vec4 Radius; };  
layout(std140) uniform SmoothnessData { float Smoothness; };  

out vec4 OutColor;

void main() {
    float alpha = ralpha(Size, FragCoord, Radius, Smoothness);
    vec4 color = vec4(1.0, 1.0, 1.0, alpha) * texture(Sampler0, TexCoord) * FragColor;

    if (color.a == 0.0) {  
        discard;
    }

    OutColor = color;
}