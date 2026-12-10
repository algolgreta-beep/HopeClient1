#version 330

layout(std140) uniform ShaderSkyData {
    vec4 screenTimeOpacity;
    vec4 primaryColor;
    vec4 secondaryColor;
    vec4 accentColor;
    vec4 params;
    vec4 extra;
};

in vec3 skyDir;
out vec4 fragColor;

float hash13(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

vec4 hash43(vec3 p) {
    vec4 q = fract(p.xyzx * vec4(0.1031, 0.1030, 0.0973, 0.1099));
    q += dot(q, q.wzxy + 33.33);
    return fract((q.xxyz + q.yzzw) * q.zywx);
}

float noise(vec3 p) {
    vec3 i = floor(p);
    vec3 f = fract(p);
    f = f * f * (3.0 - 2.0 * f);
    float a = mix(hash13(i), hash13(i + vec3(1.0, 0.0, 0.0)), f.x);
    float b = mix(hash13(i + vec3(0.0, 1.0, 0.0)), hash13(i + vec3(1.0, 1.0, 0.0)), f.x);
    float c = mix(hash13(i + vec3(0.0, 0.0, 1.0)), hash13(i + vec3(1.0, 0.0, 1.0)), f.x);
    float d = mix(hash13(i + vec3(0.0, 1.0, 1.0)), hash13(i + vec3(1.0, 1.0, 1.0)), f.x);
    return mix(mix(a, b, f.y), mix(c, d, f.y), f.z);
}

const mat3 OCTAVE = mat3(
     0.00,  0.80,  0.60,
    -0.80,  0.36, -0.48,
    -0.60, -0.48,  0.64
);

float fbm(vec3 p) {
    float value = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 5; i++) {
        value += amp * noise(p);
        p = OCTAVE * p * 2.03;
        amp *= 0.5;
    }
    return value;
}

// One layer of stars sampled in 3D cells, so the field wraps the whole dome.
vec3 starLayer(vec3 dir, float density, float keep, float radius, float time, float seed) {
    vec3 p = dir * density + seed;
    vec3 cell = floor(p);
    vec4 h = hash43(cell);
    if (h.w > keep) return vec3(0.0);
    vec3 center = 0.25 + 0.5 * h.xyz;
    float d = length(fract(p) - center);
    float core = 1.0 - smoothstep(radius * 0.25, radius, d);
    float reach = max(0.0, 1.0 - d / (radius * 1.8));
    float halo = reach * reach * 0.35;
    float twinkle = 0.55 + 0.45 * sin(time * (1.3 + 2.2 * h.y) + 40.0 * h.z);
    vec3 tint = mix(vec3(0.62, 0.76, 1.00), vec3(1.00, 0.86, 0.68), h.x);
    tint = mix(tint, vec3(1.0), 0.45);
    return tint * (core + halo) * twinkle * (0.55 + 0.9 * h.y);
}

// A couple of meteors per cycle that streak along great circles.
vec3 meteors(vec3 dir, float time) {
    vec3 acc = vec3(0.0);
    for (int k = 0; k < 3; k++) {
        float period = 3.2 + float(k) * 1.9;
        float t = time / period + float(k) * 0.41;
        float slot = floor(t);
        float f = fract(t);
        vec4 h = hash43(vec3(slot * 1.37, float(k) * 17.0 + 3.0, 9.0));
        float duration = 0.16;
        if (h.w > 0.88 || f > duration) continue;
        float phase = f / duration;

        float az = h.x * 6.2831853;
        float el = mix(0.45, 1.15, h.y);
        vec3 start = vec3(cos(az) * cos(el), sin(el), sin(az) * cos(el));
        vec3 side = normalize(cross(start, vec3(0.0, 1.0, 0.0)));
        vec3 down = cross(side, start);
        if (down.y > 0.0) down = -down;
        vec3 heading = normalize(side * (h.z * 2.0 - 1.0) + down * 0.75);
        vec3 planeNormal = normalize(cross(start, heading));

        float along = atan(dot(dir, heading), dot(dir, start));
        float dist = abs(dot(dir, planeNormal));
        float head = phase * 0.62;
        float tail = 0.20;
        float x = (along - (head - tail)) / tail;
        if (x < 0.0 || x > 1.0) continue;

        float width = mix(0.0004, 0.0024, x);
        float line = 1.0 - smoothstep(width * 0.4, width, dist);
        float fade = sin(phase * 3.14159);
        vec3 tint = mix(vec3(0.80, 0.90, 1.00), primaryColor.rgb, 0.30);
        acc += tint * line * x * x * fade * 2.2;
        acc += vec3(1.0, 0.95, 0.85) * exp(-((along - head) * (along - head) + dist * dist) * 9000.0) * fade * 1.6;
    }
    return acc;
}

void main() {
    vec3 dir = normalize(skyDir);
    float time = screenTimeOpacity.z * params.y;
    float scale = params.z;
    float intensity = params.w;
    float starAmount = extra.x;

    // The whole galaxy turns very slowly, like the real night sky.
    float spin = time * 0.018;
    float cs = cos(spin);
    float sn = sin(spin);
    vec3 d = vec3(cs * dir.x - sn * dir.z, dir.y, sn * dir.x + cs * dir.z);

    // Deep space backdrop with a soft airglow along the horizon.
    vec3 zenith = vec3(0.006, 0.008, 0.026);
    vec3 horizon = mix(vec3(0.050, 0.036, 0.105), primaryColor.rgb * 0.10, 0.35);
    vec3 color = mix(horizon, zenith, smoothstep(-0.05, 0.65, dir.y));
    color += vec3(0.11, 0.05, 0.17) * exp(-abs(dir.y) * 9.0) * 0.55;

    // Milky Way band: distance to a tilted plane, warped by noise.
    vec3 bandNormal = normalize(vec3(0.35, 0.62, -0.70));
    vec3 coreUp = normalize(vec3(0.0, 1.0, 0.0) - bandNormal * bandNormal.y);
    vec3 coreSide = cross(bandNormal, coreUp);
    vec3 coreDir = normalize(coreUp * 0.8 + coreSide * 0.6);

    float planeDist = dot(d, bandNormal);
    vec3 inPlane = d - bandNormal * planeDist;
    float coreAngle = acos(clamp(dot(normalize(inPlane + 1e-5), coreDir), -1.0, 1.0));
    float bulgeShape = exp(-coreAngle * coreAngle * 1.3);

    float warp = (fbm(d * 3.1 * scale + vec3(0.0, 0.0, 2.7)) - 0.5) * 0.14;
    float b = planeDist + warp;
    float width = mix(0.075, 0.19, bulgeShape);
    float band = exp(-b * b / (width * width));

    float clouds = fbm(d * 6.0 * scale + 1.7);
    float fine = fbm(d * 17.0 * scale + 7.3);
    float lanes = smoothstep(0.42, 0.72, fbm(d * 8.5 * scale + vec3(3.1, -2.2, 0.0)));
    float rift = exp(-(b - 0.012) * (b - 0.012) / (0.0035 + width * width * 0.10));

    vec3 warm = vec3(1.00, 0.80, 0.58);
    vec3 cool = mix(vec3(0.55, 0.70, 1.00), primaryColor.rgb, 0.40);
    vec3 rose = mix(vec3(0.95, 0.42, 0.76), secondaryColor.rgb, 0.55);

    vec3 bandColor = mix(cool, warm, bulgeShape);
    float detail = clouds * (0.35 + 0.65 * fine);
    vec3 galaxy = bandColor * band * pow(detail * 1.55, 1.7) * 1.05;
    float bulge = exp(-coreAngle * coreAngle * 2.6) * exp(-b * b / 0.022);
    galaxy += warm * bulge * pow(0.45 + 0.55 * clouds, 2.0) * 0.75 * (1.0 + 0.15 * sin(time * 0.9));
    galaxy += rose * band * pow(fine, 3.0) * 0.55;
    galaxy *= 1.0 - lanes * rift * 0.88;

    // Coloured nebula clouds drifting around the band.
    float neb = fbm(d * 2.3 * scale + vec3(time * 0.035, time * 0.025, -time * 0.02));
    float nebMask = smoothstep(0.50, 0.82, neb) * (0.35 + 0.65 * band);
    vec3 nebColor = mix(rose, cool, 0.5 + 0.5 * sin(time * 0.35 + fbm(d * 4.0 * scale + 5.0) * 6.0));
    galaxy += nebColor * nebMask * 0.38;

    // Stars: fine dust plus brighter sparse stars, denser inside the band.
    vec3 stars = vec3(0.0);
    stars += starLayer(d, 150.0, 0.16 + band * 0.22, 0.13, time, 0.0) * 0.75;
    stars += starLayer(d, 85.0, 0.06 + band * 0.05, 0.11, time, 41.0) * 1.25;
    stars += starLayer(d, 40.0, 0.025, 0.07, time, 97.0) * 1.8;
    stars *= starAmount;

    float aboveHorizon = smoothstep(-0.10, 0.12, dir.y);
    color += (galaxy * intensity * 1.15 + stars) * aboveHorizon;
    color += meteors(dir, screenTimeOpacity.z) * aboveHorizon * starAmount;

    // Gentle filmic shaping so bright cores never clip harshly.
    color = 1.0 - exp(-color * 1.35);

    float opacity = screenTimeOpacity.w * mix(1.0, 0.72, extra.y);
    fragColor = vec4(color, opacity);
}
