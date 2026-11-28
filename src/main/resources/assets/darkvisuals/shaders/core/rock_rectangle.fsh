#version 150

#moj_import <darkvisuals:common.glsl>

in vec2 FragCoord;  
in vec4 FragColor;

layout(std140) uniform SizeData { vec2 Size; };
layout(std140) uniform RadiusData { vec4 Radius; };
layout(std140) uniform SmoothnessData { float Smoothness; };
layout(std140) uniform ColorModulatorData { vec4 ColorModulator; };

out vec4 OutColor;

void main() {
    vec2 center = Size * 0.5;
    float distance = roundedBoxSDF(center - (FragCoord * Size), center - 1.0, Radius);

    float alpha = 1.0 - smoothstep(1.0 - Smoothness, 1.0, distance);
    vec4 finalColor = vec4(FragColor.rgb, FragColor.a * alpha);

    if (finalColor.a == 0.0) {  
        discard;
    }

    OutColor = finalColor * ColorModulator;
}
