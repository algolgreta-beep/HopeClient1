#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform ShahedUp {
    mat4 InvViewProj;
    float scale;
    float depthNdcScale;
};

uniform sampler2D Volume;
uniform sampler2D SceneDepth;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

float linear(float depth) {
    float ndcDepth = depthNdcScale == 1.0 ? depth : depth * 2.0 - 1.0;
    vec4 p = InvViewProj * vec4(texCoord * 2.0 - 1.0, ndcDepth, 1.0);
    return 1.0 / max(abs(p.w), 1.0e-6);
}

void main() {
    ivec2 full = textureSize(SceneDepth, 0);
    ivec2 low = textureSize(Volume, 0);
    float center = linear(texelFetch(SceneDepth, ivec2(gl_FragCoord.xy), 0).r);
    vec2 pixelScale = vec2(full) / vec2(low);
    vec2 pos = gl_FragCoord.xy / pixelScale - 0.5;
    ivec2 base = ivec2(floor(pos));
    vec2 f = fract(pos);
    vec4 sum = vec4(0.0);
    float weights = 0.0;
    vec4 nearest = vec4(0.0);
    float nearestDiff = 1.0e9;
    for (int i = 0; i < 4; i++) {
        ivec2 o = ivec2(i & 1, i >> 1);
        ivec2 tap = clamp(base + o, ivec2(0), low - 1);
        vec4 v = texelFetch(Volume, tap, 0);
        ivec2 depthTap = min(ivec2((vec2(tap) + 0.5) * pixelScale), full - 1);
        float d = linear(texelFetch(SceneDepth, depthTap, 0).r);
        float diff = abs(d - center) / max(center, 1.0e-3);
        float w = (o.x == 1 ? f.x : 1.0 - f.x) * (o.y == 1 ? f.y : 1.0 - f.y)
            * (1.0 - smoothstep(0.02, 0.08, diff));
        sum += v * w;
        weights += w;
        if (diff < nearestDiff) {
            nearestDiff = diff;
            nearest = v;
        }
    }
    vec4 color = weights > 1.0e-3 ? sum / weights : nearest;
    if (color.a < 0.002 && max(color.r, max(color.g, color.b)) < 0.002) discard;
    fragColor = color;
}
