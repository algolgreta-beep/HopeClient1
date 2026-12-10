#version 150

uniform sampler2D u_Atlas;
uniform float u_PxRange;

in vec2 vUV;
in vec4 vColor;
in float vWeight;

out vec4 fragColor;

float median(float r, float g, float b) {
    return max(min(r, g), min(max(r, g), b));
}

void main() {
    vec3 msd = texture(u_Atlas, vUV).rgb;
    float sd = median(msd.r, msd.g, msd.b);

    vec2 unitRange = vec2(u_PxRange) / vec2(textureSize(u_Atlas, 0));
    vec2 screenTexSize = vec2(1.0) / max(fwidth(vUV), vec2(1.0e-6));
    float screenPxRange = max(0.5 * dot(unitRange, screenTexSize), 1.0);

    float dist = screenPxRange * (sd - 0.5) + vWeight;
    float alpha = clamp(dist + 0.5, 0.0, 1.0);

    float a = vColor.a * alpha;
    fragColor = vec4(vColor.rgb * a, a);
}
