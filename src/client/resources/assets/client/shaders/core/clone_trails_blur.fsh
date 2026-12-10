#version 330
layout(std140) uniform CloneTrailBlur { vec4 stepSize; };
uniform sampler2D Source;
in vec2 uv;
out vec4 fragColor;
void main() {
    float weights[5] = float[](0.227027, 0.1945946, 0.1216216, 0.054054, 0.016216);
    vec3 sum = texture(Source, uv).rgb * weights[0];
    for (int i = 1; i < 5; i++) {
        sum += texture(Source, uv + stepSize.xy * float(i)).rgb * weights[i];
        sum += texture(Source, uv - stepSize.xy * float(i)).rgb * weights[i];
    }
    fragColor = vec4(sum, 1.0);
}
