#version 150

#moj_import <darkvisuals:common.glsl>

in vec2 FragCoord;  
in vec2 TexCoord;
in vec4 FragColor;

uniform sampler2D Sampler0;
layout(std140) uniform SizeData { vec2 Size; };
layout(std140) uniform RadiusData { vec4 Radius; };
layout(std140) uniform SmoothnessData { float Smoothness; };
layout(std140) uniform BlurRadiusData { float BlurRadius; };
layout(std140) uniform ColorModulatorData { vec4 ColorModulator; };

out vec4 OutColor;

const float DPI = 6.28318530718;
const float STEP = DPI / 16.0;

void main() {
    vec2 multiplier = BlurRadius / textureSize(Sampler0, 0);

    vec3 average = texture(Sampler0, TexCoord).rgb;
    for (float d = 0.0; d < DPI; d += STEP) {
        for (float i = 0.2; i <= 1.0; i += 0.2) {
            average += texture(Sampler0, TexCoord + vec2(cos(d), sin(d)) * multiplier * i).rgb;
        }
    }
    average /= 80.0;

    vec2 center = Size * 0.5;
    float distance = roundedBoxSDF(center - (FragCoord * Size), center - 1.0, Radius);

    float alpha = 1.0 - smoothstep(1.0 - Smoothness, 1.0, distance);
    vec4 finalColor = vec4(average.rgb, alpha) * FragColor;

    if (finalColor.a == 0.0) {  
        discard;
    }

    OutColor = finalColor;
}