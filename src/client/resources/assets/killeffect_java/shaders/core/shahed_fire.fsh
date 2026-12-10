#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform ShahedFire {
    mat4 InvViewProj;
    vec3 cameraLocal;
    float scale;
    float tau;
    float seed;
    float ambient;
    float depthNdcScale;
    vec3 lightDir;
    vec3 wind;
    vec4 bound;
    vec4 surgeBound;
    vec3 crater;
    vec4 dome;
    vec3 domeState;
    vec4 puff;
    vec3 puffState;
    vec4 surge;
    vec4 jetTip[8];
    vec3 jetState;
    float column;
    float erode;
};

uniform sampler2D SceneDepth;
uniform sampler2D NoiseAtlas;

layout(location = 0) in vec2 texCoord;
layout(location = 0) out vec4 fragColor;

const vec3 SUN = vec3(1.0, 0.94, 0.84) * 1.3;
const vec3 SKY = vec3(0.46, 0.53, 0.64) * 0.85;
const vec3 DUST = vec3(0.52, 0.47, 0.4);
const vec3 SOIL = vec3(0.22, 0.185, 0.15);
const vec3 SOOT = vec3(0.065, 0.06, 0.055);
const vec3 FIRE = vec3(1.0, 0.36, 0.07);
const float NOISE_SIZE = 64.0;
const float NOISE_TILE = 66.0;
const float NOISE_COLUMNS = 8.0;
const float NOISE_ATLAS = 528.0;

vec2 noise3d(vec3 p) {
    vec3 t = fract(p);
    vec2 inTile = t.xy * NOISE_SIZE + 1.0;
    float z = t.z * NOISE_SIZE - 0.5;
    float z0 = floor(z);
    float s0 = mod(z0, NOISE_SIZE);
    float s1 = mod(z0 + 1.0, NOISE_SIZE);
    vec2 o0 = vec2(mod(s0, NOISE_COLUMNS), floor(s0 / NOISE_COLUMNS)) * NOISE_TILE;
    vec2 o1 = vec2(mod(s1, NOISE_COLUMNS), floor(s1 / NOISE_COLUMNS)) * NOISE_TILE;
    vec2 a = textureLod(NoiseAtlas, (o0 + inTile) / NOISE_ATLAS, 0.0).rg;
    vec2 b = textureLod(NoiseAtlas, (o1 + inTile) / NOISE_ATLAS, 0.0).rg;
    return mix(a, b, z - z0);
}

vec3 unproject(vec2 uv, float depth) {
    float ndcDepth = depthNdcScale == 1.0 ? depth : depth * 2.0 - 1.0;
    vec4 p = InvViewProj * vec4(uv * 2.0 - 1.0, ndcDepth, 1.0);
    return p.xyz / p.w;
}

float segmentDistance(vec3 p, vec3 a, vec3 b, out float along) {
    vec3 pa = p - a, ba = b - a;
    along = clamp(dot(pa, ba) / max(dot(ba, ba), 1.0e-5), 0.0, 1.0);
    return length(pa - ba * along);
}

float chord(vec3 p, vec3 c, float r) {
    vec3 oc = p - c;
    float b = dot(oc, lightDir);
    float h = b * b - dot(oc, oc) + r * r;
    if (h <= 0.0) return 0.0;
    h = sqrt(h);
    return max(-b + h, 0.0) - max(-b - h, 0.0);
}

float sunDepth(vec3 p) {
    return domeState.x * 0.22 * chord(p, dome.xyz, dome.w)
        + puffState.x * 0.22 * chord(p, puff.xyz, puff.w);
}

float sunlight(float depth) {
    return 0.7 * exp(-depth) + 0.3 * exp(-0.15 * depth);
}

vec3 light(float sun, float sky) {
    float day = clamp((ambient - 0.3) / 0.6, 0.0, 1.0);
    return (SUN * sun * day + SKY * sky) * ambient;
}

vec3 flame(float t) {
    t = clamp(t, 0.0, 1.4);
    vec3 c = vec3(0.5, 0.12, 0.02) * smoothstep(0.04, 0.3, t);
    c = mix(c, vec3(1.0, 0.34, 0.04), smoothstep(0.25, 0.6, t));
    c = mix(c, vec3(1.0, 0.7, 0.26), smoothstep(0.6, 0.95, t));
    c = mix(c, vec3(1.0, 0.95, 0.82), smoothstep(0.95, 1.3, t));
    return c * (0.2 + 2.6 * t * t) * step(0.02, t);
}

float lumps(vec3 q, vec3 offset, float size, out vec2 big) {
    big = noise3d(q * size + offset);
    return 1.0 - length(q) + (big.r - 0.5) * 0.65 + (big.g - 0.55) * 0.6;
}

void volume(vec3 p, out float density, out vec3 color) {
    density = 0.0;
    color = vec3(0.0);
    float ground = p.y - crater.y;
    if (ground < -0.05) return;

    vec3 q = (p - dome.xyz) / dome.w;
    q.y *= 1.15;
    if (domeState.x > 0.0 && dot(q, q) < 1.69) {
        vec3 offset = vec3(seed * 3.1, seed * 1.7 - tau * 0.05, 0.2);
        vec2 big;
        float shape = lumps(q, offset, 0.38, big);
        if (shape > -0.15) {
            float fine = noise3d(p * 0.55 + vec3(seed * 7.0, -tau * 0.25, 1.3)).g;
            shape += (fine - 0.55) * (0.22 + 0.25 * tau) - erode * 0.4;
            float fill = smoothstep(0.0, 0.24, shape);
            if (fill > 0.0) {
                float r = length(q);
                vec2 unused;
                float shapeSun = lumps(q + lightDir * 0.25, offset, 0.38, unused);
                float sun = sunlight(sunDepth(p) + max(shapeSun - shape, 0.0) * 3.0);
                float sky = clamp(1.1 - shape * 1.6, 0.3, 1.0) * (0.7 + 0.3 * clamp(q.y + 0.5, 0.0, 1.0));
                float core = 1.0 - smoothstep(0.0, 0.75, r);
                vec3 albedo = mix(DUST, SOOT * 2.5,
                    clamp(smoothstep(0.5, 0.8, big.r) * 0.6 + core * 0.3 + domeState.y * 0.5, 0.0, 1.0));
                float temp = domeState.y * (0.35 + 0.9 * core + (big.r - 0.5) * 1.4 + (fine - 0.55) * 1.1)
                    + domeState.z * (0.6 + core);
                vec3 col = albedo * light(sun, sky) * (1.0 - 0.8 * smoothstep(0.15, 0.7, temp))
                    + flame(temp) + albedo * FIRE * (domeState.y * 0.7 + domeState.z * 4.0) * core;
                float sigma = domeState.x * fill;
                density += sigma;
                color += col * sigma;
            }
        }
    }

    q = (p - puff.xyz) / puff.w;
    if (puffState.x > 0.0 && dot(q, q) < 1.82) {
        vec3 offset = vec3(seed * 5.3, -tau * 0.45, 2.7);
        vec2 big;
        float shape = lumps(q, offset, 0.32, big);
        if (shape > -0.15) {
            float fine = noise3d(p * 0.6 + vec3(1.9, -tau * 0.5, seed * 9.0)).g;
            shape += (fine - 0.55) * (0.3 + 0.2 * erode) - erode * 0.45;
            float fill = smoothstep(0.0, 0.18, shape);
            if (fill > 0.0) {
                vec2 unused;
                float shapeSun = lumps(q + lightDir * 0.3, offset, 0.32, unused);
                float sun = sunlight(sunDepth(p) + max(shapeSun - shape, 0.0) * 3.0);
                float sky = clamp(1.1 - shape * 1.5, 0.3, 1.0) * (0.6 + 0.4 * clamp(q.y + 0.5, 0.0, 1.0));
                vec3 albedo = mix(SOOT * 2.2, SOOT, smoothstep(0.0, 0.2, shape));
                float temp = puffState.y * (0.3 + 0.9 * (1.0 - length(q)) + (big.r - 0.5) * 1.3 - q.y * 0.25);
                vec3 col = albedo * light(sun, sky) * (1.0 - 0.8 * smoothstep(0.15, 0.7, temp))
                    + flame(temp) + SOOT * FIRE * puffState.y * 3.0;
                float sigma = puffState.x * fill;
                density += sigma;
                color += col * sigma;
            }
        }
    }

    if (surge.z > 0.0 && ground < surge.y * 3.5) {
        float dr = (length(p.xz - crater.xz) - surge.x) / surge.w;
        if (dr < 2.5) {
            float front = exp(-dr * dr) + 0.25 * (1.0 - smoothstep(-1.0, 0.0, dr));
            vec2 n = noise3d(vec3(p.xz * 0.16, ground * 0.3 - tau * 0.12) + seed * 0.7);
            float lump = n.r + (n.g - 0.5) * 0.6;
            float fill = front * exp(-max(ground, 0.0) / (surge.y * (0.5 + lump)))
                * smoothstep(0.4, 0.8, lump + front * 0.1);
            if (fill > 0.0) {
                float sky = 0.55 + 0.45 * clamp(ground / surge.y, 0.0, 1.0);
                float sigma = surge.z * fill;
                density += sigma;
                color += DUST * 0.95 * light(sunlight(sunDepth(p)), sky) * sigma;
            }
        }
    }

    if (jetState.z > 0.0) {
        float best = 0.0;
        for (int i = 0; i < 8; i++) {
            float along;
            float dist = segmentDistance(p, crater, jetTip[i].xyz, along);
            float k = 1.0 - clamp(dist / (mix(jetState.x, jetState.y, along) * jetTip[i].w), 0.0, 1.0);
            best = max(best, k * smoothstep(0.03, 0.2, along) * (0.65 + 0.35 * along));
        }
        if (best > 0.0) {
            vec2 n = noise3d(p * 0.85 + vec3(seed * 2.0, -tau * 0.3, 0.6));
            float fill = smoothstep(0.25, 0.7, best + (n.g - 0.55) * 1.1 + (n.r - 0.5) * 0.5);
            if (fill > 0.0) {
                float sigma = jetState.z * fill;
                density += sigma;
                color += SOIL * light(sunlight(sunDepth(p)), 0.75) * sigma;
            }
        }
    }

    if (column > 0.0 && ground > 0.0 && p.y < puff.y) {
        vec2 axis = crater.xz + wind.xz * ground * 0.8;
        float rad = 0.25 + 0.14 * ground;
        float hc = length(p.xz - axis);
        if (hc < rad * 1.6) {
            float n = noise3d(vec3(p.xz * 0.45, ground * 0.22 - tau * 0.4) + seed).r;
            float fill = 1.0 - smoothstep(0.35, 1.0, hc / rad + (n - 0.5) * 0.9);
            if (fill > 0.0) {
                float sigma = column * fill;
                density += sigma;
                color += SOOT * 1.6 * light(sunlight(sunDepth(p)), 0.8) * sigma;
            }
        }
    }
    if (density > 0.0) color /= density;
}

vec2 sphereHit(vec3 o, vec3 rd, vec4 sphere) {
    vec3 oc = o - sphere.xyz;
    float b = dot(oc, rd);
    float h = b * b - dot(oc, oc) + sphere.w * sphere.w;
    if (h <= 0.0) return vec2(1.0e9, -1.0e9);
    h = sqrt(h);
    return vec2(-b - h, -b + h);
}

vec2 cylinderHit(vec3 o, vec3 rd, vec4 cylinder) {
    vec2 oc = o.xz - cylinder.xy;
    float a = dot(rd.xz, rd.xz);
    float b = dot(oc, rd.xz);
    float k = dot(oc, oc) - cylinder.z * cylinder.z;
    vec2 t;
    if (a < 1.0e-6) {
        if (k > 0.0) return vec2(1.0e9, -1.0e9);
        t = vec2(-1.0e9, 1.0e9);
    } else {
        float h = b * b - a * k;
        if (h <= 0.0) return vec2(1.0e9, -1.0e9);
        h = sqrt(h);
        t = vec2((-b - h) / a, (-b + h) / a);
    }
    float y0 = crater.y - 0.1, y1 = crater.y + cylinder.w;
    if (abs(rd.y) < 1.0e-6) {
        if (o.y < y0 || o.y > y1) return vec2(1.0e9, -1.0e9);
    } else {
        float ta = (y0 - o.y) / rd.y, tb = (y1 - o.y) / rd.y;
        t = vec2(max(t.x, min(ta, tb)), min(t.y, max(ta, tb)));
    }
    return t;
}

void main() {
    ivec2 full = textureSize(SceneDepth, 0);
    float depth = texelFetch(SceneDepth, min(ivec2(texCoord * vec2(full)), full - 1), 0).r;
    vec2 uv = texCoord;
    vec3 origin = cameraLocal;
    vec3 rd = normalize(unproject(uv, 0.0));
    float sceneDist = depth <= 1.0e-7 ? 1.0e6 : length(unproject(uv, depth));
    vec2 a = sphereHit(origin, rd, bound);
    vec2 b = surge.z > 0.0 ? cylinderHit(origin, rd, surgeBound) : vec2(1.0e9, -1.0e9);
    float t0 = max(min(a.x, b.x), 0.05);
    float t1 = min(max(a.y, b.y), sceneDist);
    if (t1 <= t0) discard;
    int steps = int(clamp(ceil((t1 - t0) / 0.16), 10.0, 48.0));
    float dt = (t1 - t0) / float(steps);
    float jitter = fract(52.9829189 * fract(dot(gl_FragCoord.xy, vec2(0.06711056, 0.00583715))));
    vec3 acc = vec3(0.0);
    float trans = 1.0;
    for (int i = 0; i < steps; i++) {
        if (trans < 0.02) break;
        float t = t0 + (float(i) + jitter) * dt;
        float density;
        vec3 color;
        volume(origin + rd * t, density, color);
        if (density <= 1.0e-3) continue;
        density *= smoothstep(0.6, 2.2, t);
        float alpha = 1.0 - exp(-density * dt);
        acc += trans * alpha * color;
        trans *= 1.0 - alpha;
    }
    float alpha = 1.0 - trans;
    if (alpha < 0.002) discard;
    fragColor = vec4(acc, alpha);
}
