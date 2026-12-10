#version 150

uniform sampler2D u_Atlas;

in vec2 vUV;
in vec4 vColor;
in float vWeight;

out vec4 fragColor;

void main() {
    vec4 t = texture(u_Atlas, vUV);
    float radius = length(vUV - vec2(0.5));
    float edge = max(fwidth(radius), 0.001);
    float circle = 1.0 - smoothstep(0.5 - edge, 0.5, radius);
    float a = t.a * vColor.a * mix(1.0, circle, vWeight);
    fragColor = vec4(t.rgb * vColor.rgb * a, a);
}
