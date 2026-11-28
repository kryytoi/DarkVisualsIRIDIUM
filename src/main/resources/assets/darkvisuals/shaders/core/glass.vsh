#version 150

#moj_import <darkvisuals:common.glsl>

in vec3 Position;
in vec4 Color;

uniform sampler2D Sampler0;
layout(std140) uniform ModelViewMatData { mat4 ModelViewMat; };
layout(std140) uniform ProjMatData { mat4 ProjMat; };

layout(std140) uniform RectData { vec4 Rect; };
layout(std140) uniform ScreenData { vec4 Screen; };
layout(std140) uniform RadiusData { vec4 Radius; };
layout(std140) uniform CutsData { vec4 Cuts; };
layout(std140) uniform TintData { vec4 Tint; };
layout(std140) uniform GlassData { vec4 Glass; };
layout(std140) uniform Blob0Data { vec4 Blob0; };
layout(std140) uniform Blob1Data { vec4 Blob1; };
layout(std140) uniform BlobsData { vec2 Blobs; };
layout(std140) uniform BlurRadiusData { float BlurRadius; };

out vec2 fragCoord;
out vec2 texCoord;
out vec2 screenCoord;
out vec4 cornerRadii;
out vec4 cutSizes;
out vec4 tintColor;
out vec4 glass;
out vec4 blob0;
out vec4 blob1;
out vec2 blobs;
out float guiScale;
out float blurRadius;
out vec2 texelSize;
out float globalAlphaIn;

void main() {
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);

    fragCoord = rvertexcoord(gl_VertexID);
    texCoord = gl_Position.xy * 0.5 + 0.5;
    screenCoord = Rect.xy + fragCoord * Rect.zw;

    cornerRadii = Radius;
    cutSizes = Cuts;
    tintColor = Tint;
    glass = Glass;
    blob0 = Blob0;
    blob1 = Blob1;
    blobs = Blobs;
    guiScale = Screen.z;
    blurRadius = BlurRadius;
    texelSize = 1.0 / textureSize(Sampler0, 0);
    globalAlphaIn = Screen.w;
}
