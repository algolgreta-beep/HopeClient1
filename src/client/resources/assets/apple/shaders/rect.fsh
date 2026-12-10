#version 150

in vec2 vLocal;
in vec4 vParams;
in vec4 vFill;
in vec4 vBorder;
in float vSoft;

out vec4 fragColor;

float sdRoundBox(vec2 p, vec2 b, float r) {
    vec2 q = abs(p) - b + vec2(r);
    return length(max(q, vec2(0.0))) + min(max(q.x, q.y), 0.0) - r;
}

void main() {
    float r = min(vParams.z, min(vParams.x, vParams.y));
    float d = sdRoundBox(vLocal, vParams.xy, r);

    float aa = 1.0 + vSoft;
    float outer = clamp(0.5 - d / aa, 0.0, 1.0);

    float bw = vParams.w;
    float inner = 1.0;
    if (bw > 0.0) {
        inner = clamp(0.5 - (d + bw) / aa, 0.0, 1.0);
    }

    vec4 f = vec4(vFill.rgb * vFill.a, vFill.a);
    vec4 b = vec4(vBorder.rgb * vBorder.a, vBorder.a);
    fragColor = mix(b, f, inner) * outer;
}
