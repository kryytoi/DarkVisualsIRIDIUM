#version 150
uniform sampler2D Sampler0;
layout(std140) uniform BlurDirection { vec4 direction; };
in vec2 texCoord;
out vec4 fragColor;
void main() {
    vec3 color=texture(Sampler0,texCoord).rgb*0.227027;
    for(int i=1;i<=4;i++) {
        float weight=i==1?0.1945946:i==2?0.1216216:i==3?0.054054:0.016216;
        vec2 offset=direction.xy*float(i);
        color+=(texture(Sampler0,clamp(texCoord+offset,vec2(0),vec2(1))).rgb
              + texture(Sampler0,clamp(texCoord-offset,vec2(0),vec2(1))).rgb)*weight;
    }
    fragColor=vec4(color,1.0);
}
