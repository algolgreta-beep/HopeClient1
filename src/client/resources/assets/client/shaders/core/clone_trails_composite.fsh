#version 330
layout(std140) uniform CloneTrailColor { vec4 tintStrength; };
uniform sampler2D Glow;
uniform sampler2D Core;
in vec2 uv;
out vec4 fragColor;
void main() {
    float g = texture(Glow, uv).r;
    float c = texture(Core, uv).r;
    vec3 color = tintStrength.rgb * (g * 0.95 + c * 0.45);
    color += vec3(0.85, 0.92, 1.0) * c * c * 0.35;
    fragColor = vec4(color * tintStrength.a, 1.0);
}
