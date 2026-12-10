#version 330 core
in vec2 vPos;
out vec4 frag;
uniform sampler2D uBackdrop;
uniform vec4 uCapture;
uniform vec4 uRect;
uniform vec2 uPointer;
uniform float uRadius;
uniform float uScale;
uniform float uHover;
uniform float uPrimary;
uniform float uAlpha;

vec3 backdrop(vec2 point) {
    vec2 uv = (point - uCapture.xy) / uCapture.zw;
    uv.y = 1.0 - uv.y;
    vec2 tap = vec2(2.5 * uScale) / uCapture.zw;
    vec3 col = texture(uBackdrop, uv).rgb * .24;
    col += texture(uBackdrop, uv + vec2(tap.x, 0)).rgb * .12;
    col += texture(uBackdrop, uv - vec2(tap.x, 0)).rgb * .12;
    col += texture(uBackdrop, uv + vec2(0, tap.y)).rgb * .12;
    col += texture(uBackdrop, uv - vec2(0, tap.y)).rgb * .12;
    col += texture(uBackdrop, uv + tap).rgb * .07;
    col += texture(uBackdrop, uv - tap).rgb * .07;
    col += texture(uBackdrop, uv + vec2(tap.x, -tap.y)).rgb * .07;
    col += texture(uBackdrop, uv + vec2(-tap.x, tap.y)).rgb * .07;
    return col;
}

void main() {
    vec2 halfSize = uRect.zw * .5;
    vec2 p = vPos - uRect.xy - halfSize;
    vec2 q = abs(p) - halfSize + uRadius;
    float distance = length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - uRadius;
    float coverage = clamp(.5 - distance, 0.0, 1.0);
    if (coverage <= 0.0) discard;
    vec2 n = sign(p) * max(q, vec2(0.0));
    if (dot(n, n) < .0001) n = abs(q.x) < abs(q.y) ? vec2(sign(p.x), 0) : vec2(0, sign(p.y));
    n /= max(length(n), .0001);
    float rim = exp(min(distance, 0.0) / (7.0 * uScale));
    vec2 refracted = vPos - n * rim * (5.0 + 1.5 * uHover) * uScale - p * .014;
    vec3 color = backdrop(refracted);
    vec3 tint = mix(vec3(.94, .98, 1), vec3(.055, .19, .27), uPrimary);
    color = mix(color, tint, mix(.64, .76, uPrimary) + .035 * uHover);
    float topLight = pow(clamp(.5 - p.y / uRect.w, 0, 1), 3);
    color += vec3(.07, .085, .095) * topLight;
    float pointer = exp(-dot(vPos - uPointer, vPos - uPointer) / pow(105.0 * uScale, 2));
    color += vec3(.035, .045, .05) * pointer * uHover;
    float edge = 1.0 - smoothstep(.35 * uScale, 1.65 * uScale, -distance);
    float light = clamp(.54 - .32 * n.y - .18 * n.x, .13, 1);
    color = mix(color, vec3(.91, .98, 1), edge * light * (.48 + .18 * uHover));
    float innerEdge = exp(-pow((-distance - 2.5 * uScale) / (1.6 * uScale), 2));
    color += vec3(.02, .027, .03) * innerEdge * light;
    frag = vec4(clamp(color, 0.0, 1.0), 1.0) * coverage * uAlpha;
}
