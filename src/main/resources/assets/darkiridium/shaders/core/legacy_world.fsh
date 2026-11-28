#version 150
in vec4 vertexColor;
#ifdef TEXTURED
uniform sampler2D Sampler0;
in vec2 texCoord;
#endif
out vec4 fragColor;
void main() {
    vec4 value = vertexColor;
#ifdef TEXTURED
    value *= texture(Sampler0, texCoord);
#endif
    if (value.a < 0.003) discard;
    fragColor = value;
}
