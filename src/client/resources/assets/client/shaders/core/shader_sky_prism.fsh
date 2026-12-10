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

vec4 hashCell(vec3 cell) {
    vec4 p = fract(cell.xyzx * vec4(0.1031, 0.1030, 0.0973, 0.1099));
    p += dot(p, p.wzxy + 33.33);
    return fract((p.xxyz + p.yzzw) * p.zywx);
}

void main() {
    vec3 dir = normalize(skyDir);
    float time = screenTimeOpacity.z * params.y;
    float elevation = smoothstep(-0.20, 0.80, dir.y);
    vec3 horizon = vec3(0.17, 0.42, 0.45);
    vec3 zenith = vec3(0.025, 0.036, 0.13);
    vec3 color = mix(horizon, zenith, elevation);
    color *= mix(0.16, 1.0, smoothstep(-0.65, 0.04, dir.y));

    // Sample cells in 3D so the mosaic wraps across the entire skybox.
    vec3 point = dir * (4.8 * params.z);
    vec3 cell = floor(point);
    vec3 local = fract(point);
    float nearest = 1e6;
    float second = 1e6;
    vec4 facet = vec4(0.0);
    for (int z = -1; z <= 1; z++) {
        for (int y = -1; y <= 1; y++) {
            for (int x = -1; x <= 1; x++) {
                vec3 offset = vec3(x, y, z);
                vec4 seed = hashCell(cell + offset);
                vec3 delta = offset + 0.22 + 0.56 * seed.xyz - local;
                float distanceSq = dot(delta, delta);
                if (distanceSq < nearest) {
                    second = nearest;
                    nearest = distanceSq;
                    facet = seed;
                } else {
                    second = min(second, distanceSq);
                }
            }
        }
    }

    // Use the sample footprint before identifying the sharp cell edges.
    float footprint = 2.0 * length(fwidth(point));
    float gap = second - nearest;
    float edge = 1.0 - smoothstep(0.008, 0.028 + footprint, gap);
    float bevel = exp(-12.0 * gap);
    float wave = 0.5 + 0.5 * sin(dot(dir, vec3(6.0, 9.0, -4.0)) - 0.45 * time);
    vec3 glass = mix(primaryColor.rgb, secondaryColor.rgb, mix(facet.w, wave, 0.35));
    float facetsVisible = smoothstep(-0.13, 0.34, dir.y);
    color += glass * facetsVisible * params.w
        * (0.05 + 0.14 * facet.x + bevel * 0.13 + edge * (0.13 + 0.15 * wave));

    float dawn = exp(-abs(dir.y - 0.025) * 18.0);
    color += vec3(0.42, 0.23, 0.12) * dawn * (0.14 + 0.18 * wave);

    if (extra.x > 0.0) {
        vec3 dust = dir * 145.0;
        vec4 speck = hashCell(floor(dust));
        float radius = length(fract(dust) - (0.35 + 0.30 * speck.xyz));
        float spark = 1.0 - smoothstep(0.09, 0.23, radius);
        float twinkle = 0.65 + 0.35 * sin(1.1 * time + 31.0 * speck.w);
        color += vec3(0.91, 0.96, 1.0) * spark * twinkle * facetsVisible
            * step(1.0 - 0.20 * extra.x, speck.w) * extra.x;
    }

    float opacity = screenTimeOpacity.w * mix(1.0, 0.72, extra.y);
    fragColor = vec4(color, opacity);
}
