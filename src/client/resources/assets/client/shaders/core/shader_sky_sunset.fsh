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

float hash12(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

vec4 hash43(vec3 p) {
    vec4 q = fract(p.xyzx * vec4(0.1031, 0.1030, 0.0973, 0.1099));
    q += dot(q, q.wzxy + 33.33);
    return fract((q.xxyz + q.yzzw) * q.zywx);
}

float noise2(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    float a = hash12(i);
    float b = hash12(i + vec2(1.0, 0.0));
    float c = hash12(i + vec2(0.0, 1.0));
    float d = hash12(i + vec2(1.0, 1.0));
    return mix(mix(a, b, u.x), mix(c, d, u.x), u.y);
}

const mat2 OCTAVE = mat2(1.62, 1.18, -1.18, 1.62);

float fbm2(vec2 p) {
    float value = 0.0;
    float amp = 0.5;
    for (int i = 0; i < 5; i++) {
        value += amp * noise2(p);
        p = OCTAVE * p;
        amp *= 0.5;
    }
    return value;
}

float cloudField(vec2 uv, float time) {
    return fbm2(uv) * 0.78 + fbm2(uv * 2.6 + vec2(4.0 + time * 0.045, time * 0.02)) * 0.34;
}

// A few birds gliding across the sunset, flapping their wings.
float birds(vec3 dir, float time) {
    float ink = 0.0;
    for (int i = 0; i < 5; i++) {
        float fi = float(i);
        float cycle = 26.0 + fi * 5.0;
        float phase = fract(time / cycle + fi * 0.23);
        float az = mix(-1.1, 1.1, phase) + fi * 0.06;
        float el = 0.07 + 0.035 * fi + 0.012 * sin(time * 0.8 + fi * 1.7);
        vec3 center = normalize(vec3(-cos(az) * cos(el), sin(el), sin(az) * cos(el)));
        if (dot(dir, center) < 0.0) continue;
        vec3 right = normalize(cross(center, vec3(0.0, 1.0, 0.0)));
        vec3 up = cross(right, center);
        float sz = 0.011 - fi * 0.0012;
        float u = dot(dir, right) / sz;
        float v = dot(dir, up) / sz;
        if (abs(u) > 1.0 || abs(v) > 1.2) continue;
        float flap = sin(time * 8.0 + fi * 2.3);
        float wing = abs(u) * (0.30 + 0.50 * flap) - u * u * 0.25;
        float thick = 0.13 * (1.0 - abs(u) * 0.75);
        ink = max(ink, 1.0 - smoothstep(thick * 0.5, thick, abs(v - wing)));
    }
    return ink;
}

void main() {
    vec3 dir = normalize(skyDir);
    float time = screenTimeOpacity.z * params.y;
    float scale = params.z;
    float intensity = params.w;
    float h = dir.y;

    // Low evening sun in the west, where Minecraft's sun actually sets.
    vec3 sunDir = normalize(vec3(-1.0, 0.065, 0.16));
    float sunDot = dot(dir, sunDir);
    float sunSide = sunDot * 0.5 + 0.5;
    float g = max(sunDot, 0.0);

    // Layered sky gradient, lightly tinted by the module colours.
    vec3 horizonColor = vec3(1.00, 0.70, 0.40);
    vec3 lowColor = vec3(0.98, 0.48, 0.30);
    vec3 midColor = mix(vec3(0.58, 0.30, 0.56), secondaryColor.rgb * 0.70, 0.30);
    vec3 zenithColor = mix(vec3(0.10, 0.11, 0.30), primaryColor.rgb * 0.30, 0.30);

    float t = clamp(h, 0.0, 1.0);
    vec3 sky = mix(horizonColor, lowColor, smoothstep(0.0, 0.07, t));
    sky = mix(sky, midColor, smoothstep(0.05, 0.30, t));
    sky = mix(sky, zenithColor, smoothstep(0.24, 0.90, t));
    sky = mix(sky * vec3(0.74, 0.78, 1.06), sky * vec3(1.14, 1.00, 0.88), sunSide);

    // Belt of Venus: the pink band opposite the setting sun.
    float belt = exp(-pow((h - 0.11) * 8.0, 2.0)) * smoothstep(0.25, -0.65, sunDot);
    sky += vec3(0.60, 0.30, 0.46) * belt * 0.40;

    // Atmospheric scattering around the sun.
    float breathe = 1.0 + 0.12 * sin(time * 1.3) + 0.05 * sin(time * 3.1);
    sky += vec3(1.00, 0.52, 0.22) * pow(g, 5.0) * 0.55 * breathe;
    sky += vec3(1.00, 0.76, 0.46) * pow(g, 48.0) * 0.85 * breathe;

    // Soft crepuscular rays fanning out from the sun.
    vec3 sunRight = normalize(cross(sunDir, vec3(0.0, 1.0, 0.0)));
    vec3 sunUp = cross(sunRight, sunDir);
    float rayAngle = atan(dot(dir, sunUp), dot(dir, sunRight));
    float spinAngle = rayAngle + time * 0.025;
    float rays = smoothstep(0.35, 0.85, noise2(vec2(spinAngle * 6.0, time * 0.18)))
        * (0.55 + 0.45 * noise2(vec2(spinAngle * 15.0 + 7.0, time * 0.35)));
    sky += vec3(1.00, 0.64, 0.34) * rays * pow(g, 6.0) * smoothstep(-0.02, 0.12, h) * 0.30;

    // Sun disc, slightly flattened as it touches the horizon.
    float sunAngle = acos(clamp(sunDot, -1.0, 1.0));
    float sunRadius = 0.036;
    float disc = 1.0 - smoothstep(sunRadius * 0.82, sunRadius, sunAngle);
    disc *= smoothstep(-0.012, 0.006, h);
    sky = mix(sky, vec3(1.00, 0.88, 0.66) * 2.1, disc);

    // Drifting cloud deck projected on a dome above the player.
    if (h > -0.03) {
        float lift = max(h, 0.0) + 0.085;
        vec2 uv = dir.xz / lift;
        uv = uv * (0.30 / scale) + vec2(time * 0.045, time * 0.014);
        float field = cloudField(uv, time);
        float coverage = mix(0.62, 0.50, smoothstep(0.0, 0.45, h));
        float density = smoothstep(coverage, coverage + 0.24, field);

        vec2 towardSun = normalize(sunDir.xz) * 0.07;
        float shifted = cloudField(uv + towardSun, time);
        float lit = clamp((field - shifted) * 5.5 + 0.55, 0.0, 1.0);

        vec3 cloudShadow = mix(vec3(0.30, 0.17, 0.33), midColor * 0.55, 0.40);
        vec3 cloudLight = mix(vec3(1.00, 0.52, 0.34), vec3(1.00, 0.86, 0.60), pow(g, 4.0));
        vec3 cloudColor = mix(cloudShadow, cloudLight, lit * (0.40 + 0.60 * sunSide));
        cloudColor += vec3(1.00, 0.62, 0.30) * pow(g, 10.0) * (1.0 - density * 0.55) * 0.9;

        float fade = smoothstep(-0.03, 0.07, h) * (1.0 - smoothstep(0.55, 0.98, h) * 0.55);
        sky = mix(sky, cloudColor, density * fade * 0.88 * intensity);
        sky += vec3(1.00, 0.70, 0.40) * pow(g, 24.0) * density * fade * 0.45;
        sky = mix(sky, vec3(0.10, 0.05, 0.09), birds(dir, time) * smoothstep(-0.01, 0.03, h) * 0.85);
    }

    // First stars appear high up, away from the sun.
    if (extra.x > 0.0) {
        vec3 p = dir * 120.0;
        vec4 s = hash43(floor(p));
        float r = length(fract(p) - (0.25 + 0.5 * s.xyz));
        float star = (1.0 - smoothstep(0.03, 0.12, r)) * step(0.88, s.w);
        float twinkle = 0.6 + 0.4 * sin(time * 1.6 + s.y * 30.0);
        float visible = smoothstep(0.30, 0.85, h) * smoothstep(0.35, -0.55, sunDot);
        sky += vec3(1.0, 0.95, 0.88) * star * twinkle * visible * extra.x;
    }

    // Below the horizon: warm haze with a shimmering sun path.
    if (h < 0.0) {
        float depth = smoothstep(0.0, -0.40, h);
        vec3 haze = mix(horizonColor * 0.45, vec3(0.06, 0.04, 0.09), depth);
        vec3 mirrored = vec3(dir.x, -h, dir.z);
        float facing = max(dot(mirrored, sunDir), 0.0);
        float path = pow(facing, 70.0);
        vec2 water = dir.xz / (0.03 - h);
        // Waves roll in towards the viewer and shimmer.
        float w1 = noise2(vec2(water.x * 2.4 + time * 1.4, water.y * 0.35 + time * 0.15));
        float w2 = noise2(vec2(water.x * 5.1 - time * 0.9, water.y * 0.8 + 3.0 - time * 0.2));
        float ripple = w1 * w2;
        haze *= 0.82 + 0.36 * w1;
        haze += vec3(1.00, 0.70, 0.38) * path * smoothstep(0.12, 0.45, ripple) * 1.3;
        // Glints dancing on the sun path.
        vec2 gp = water * vec2(22.0, 7.0);
        float gh = hash12(floor(gp) + floor(time * 6.0));
        float gd = length((fract(gp) - 0.5) * vec2(1.0, 2.2));
        float glint = step(0.90, gh) * (1.0 - smoothstep(0.08, 0.30, gd));
        haze += vec3(1.00, 0.92, 0.74) * glint * pow(facing, 90.0) * (1.0 - depth) * 2.2;
        sky = mix(sky, haze, smoothstep(0.0, -0.035, h));
    }

    sky = 1.0 - exp(-sky * 1.25);

    float opacity = screenTimeOpacity.w * mix(1.0, 0.72, extra.y);
    fragColor = vec4(sky, opacity);
}
