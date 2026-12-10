#version 330

uniform sampler2D Before;      // scene without hands
uniform sampler2D After;       // scene with hands
uniform sampler2D Blurred;     // blurred scene (glass)
uniform sampler2D DepthBefore;
uniform sampler2D DepthAfter;

layout(std140) uniform HandsData {
    vec4 info;    // width, height, time, mode
    vec4 tint;    // rgb, strength
    vec4 extra;   // useItemColor, quality, 0, 0
};

in vec2 texCoord;
out vec4 fragColor;

// 0 = glass, 1 = fire, 2 = neon, 3 = hologram, 4 = void
float hand(vec2 uv) {
    if (uv.x < 0.0 || uv.y < 0.0 || uv.x > 1.0 || uv.y > 1.0) return 0.0;
    float a = texture(DepthAfter, uv).r;
    float b = texture(DepthBefore, uv).r;
    return a < b - 0.00001 ? 1.0 : 0.0;
}

float h21(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }
float noise(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    return mix(mix(h21(i), h21(i + vec2(1, 0)), f.x), mix(h21(i + vec2(0, 1)), h21(i + vec2(1, 1)), f.x), f.y);
}
float fbm(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) { v += a * noise(p); p = p * 2.03 + 11.7; a *= 0.5; }
    return v;
}

// soft edge: how much hand is around (cheap 8-tap ring)
float ring(vec2 uv, vec2 px, float r) {
    float s = 0.0;
    for (int i = 0; i < 8; i++) {
        float ang = float(i) * 0.785398;
        s += hand(uv + vec2(cos(ang), sin(ang)) * px * r);
    }
    return s / 8.0;
}

void main() {
    vec2 res = info.xy;
    vec2 px = 1.0 / res;
    float t = info.z;
    int mode = int(info.w + 0.5);
    float k = tint.a;
    vec3 col = tint.rgb;

    vec3 before = texture(Before, texCoord).rgb;
    vec3 after = texture(After, texCoord).rgb;
    float m = hand(texCoord);

    if (mode == 1) {
        // ---- fire: flames rising from the hands' silhouette ----
        vec3 base = mix(before, after, m);
        float height = 46.0 * k;
        float heat = 0.0;
        if (m < 0.5) {
            // look downward (flames go up): nearest hand pixel below with a wobble
            for (int i = 1; i <= 12; i++) {
                float d = float(i) / 12.0;
                float wob = (noise(vec2(texCoord.x * 40.0, t * 3.0 + d * 4.0)) - 0.5) * 18.0 * d;
                vec2 s = texCoord + vec2(wob * px.x, -d * height * px.y);
                if (hand(s) > 0.5) { heat = 1.0 - d; break; }
            }
            heat = max(heat, ring(texCoord, px, 3.0) * 0.8);
        } else {
            heat = (1.0 - ring(texCoord, px, 5.0)) * 0.9;   // inner rim glows
        }
        float n = fbm(vec2(texCoord.x * res.x / 26.0, texCoord.y * res.y / 26.0 - t * 2.4));
        float f = clamp(heat * (0.55 + n * 0.9) - 0.12, 0.0, 1.0);
        f = pow(f, 1.4);
        vec3 fire = extra.x > 0.5
            ? mix(vec3(0.9, 0.12, 0.02), mix(vec3(1.0, 0.55, 0.05), vec3(1.0, 0.95, 0.7), f), f)
            : mix(col * 0.35, mix(col, vec3(1.0), f * 0.6), f);
        fragColor = vec4(base + fire * f * 1.6, 1.0);
        return;
    }

    if (m < 0.5) {
        // only edge glow spills outside
        if (mode == 2 || mode == 0) {
            float g = ring(texCoord, px, 2.0) + ring(texCoord, px, 5.0) * 0.6;
            float pulse = mode == 2 ? 0.75 + 0.25 * sin(t * 3.0) : 0.45;
            fragColor = vec4(before + col * g * pulse * k * 0.9, 1.0);
        } else {
            fragColor = vec4(before, 1.0);
        }
        return;
    }

    float edge = 1.0 - ring(texCoord, px, 2.0);
    vec3 outc;
    if (mode == 0) {
        // ---- glass: blurred refraction + tint + fresnel rim + moving shine ----
        vec2 off = vec2(after.r - after.b, after.g - 0.5) * 0.012 * k;
        vec3 blur = texture(Blurred, texCoord + off).rgb;
        outc = mix(blur, blur * (0.6 + col * 0.7), 0.35 * k);
        outc += col * edge * 0.9;
        float shine = smoothstep(0.03, 0.0, abs(fract(texCoord.x + texCoord.y * 0.6 - t * 0.18) - 0.5));
        outc += vec3(shine) * 0.25;
    } else if (mode == 2) {
        // ---- neon: dark core, bright pulsing contour ----
        float lum = dot(after, vec3(0.299, 0.587, 0.114));
        outc = after * 0.25 + col * lum * 0.35 + col * edge * (1.6 + sin(t * 3.0) * 0.4);
    } else if (mode == 3) {
        // ---- hologram: chroma split, scanlines, flicker ----
        float r = texture(After, texCoord + vec2(px.x * 2.5, 0)).r;
        float b = texture(After, texCoord - vec2(px.x * 2.5, 0)).b;
        vec3 h = vec3(r, after.g, b);
        float lum = dot(h, vec3(0.333));
        float scan = 0.65 + 0.35 * sin(texCoord.y * res.y * 1.4 - t * 12.0);
        float flick = 0.9 + 0.1 * noise(vec2(t * 20.0, 0.0));
        vec3 holo = col * (lum * 1.4 + 0.15) * scan * flick + col * edge;
        outc = mix(before, holo + before * 0.25, 0.85);
    } else {
        // ---- void: starfield cut-out that looks into space ----
        vec2 uv = texCoord * res / 140.0;
        float stars = pow(h21(floor(uv * 8.0 + floor(t * 0.5))), 40.0) * 2.0;
        float neb = fbm(uv * 1.5 + t * 0.05);
        outc = col * neb * 0.6 + vec3(stars) + col * edge * 1.4;
    }
    fragColor = vec4(mix(after, outc, clamp(k, 0.0, 1.0) * 0.5 + 0.5), 1.0);
}
