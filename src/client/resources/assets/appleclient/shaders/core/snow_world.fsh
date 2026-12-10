#version 150

in vec2 vWorldXZ;
in vec4 vColor;
in vec3 vLocalPos;

out vec4 OutColor;

float hash12(vec2 p) {
    vec3 p3 = fract(vec3(p.xyx) * 0.1031);
    p3 += dot(p3, p3.yzx + 33.33);
    return fract((p3.x + p3.y) * p3.z);
}

float common_noise(vec2 p) {
    vec2 i = floor(p);
    vec2 f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash12(i + vec2(0.0, 0.0)), hash12(i + vec2(1.0, 0.0)), u.x),
               mix(hash12(i + vec2(0.0, 1.0)), hash12(i + vec2(1.0, 1.0)), u.x), u.y);
}

float fbm(vec2 x) {
    float v = 0.0;
    float a = 0.5;
    vec2 shift = vec2(100.0);
    mat2 rot = mat2(cos(0.5), sin(0.5), -sin(0.5), cos(0.5));
    for (int i = 0; i < 4; ++i) {
        v += a * common_noise(x);
        x = rot * x * 2.0 + shift;
        a *= 0.5;
    }
    return v;
}

float snowHeight(vec2 pos) {
    return fbm(pos * 0.36) * 0.74 + common_noise(pos * 1.55) * 0.26;
}

vec3 applyLighting(vec3 albedo, float shade, float light) {
    vec3 nightTint = vec3(0.64, 0.72, 0.96);
    vec3 dayTint = vec3(1.0, 1.0, 1.0);
    vec3 snowTint = mix(nightTint, dayTint, light);
    float effLight = mix(0.08, 1.0, pow(clamp(light, 0.0, 1.0), 1.10));
    return clamp(albedo * shade * snowTint * effLight, 0.0, 1.0);
}

// Minecraft-style pixel boot depression inside [0..1]x[0..1]
bool inFootprintBox(vec2 uv) {
    vec2 q = floor(uv * vec2(8.0, 10.0)) / vec2(8.0, 10.0) + vec2(0.0625, 0.05);
    return q.x >= 0.14 && q.x <= 0.86 && q.y >= 0.10 && q.y <= 0.90;
}

void main() {
    float progress = clamp(vColor.g, 0.0, 1.0);
    if (progress <= 0.001) discard;

    float alpha = vColor.a;
    if (alpha <= 0.008) discard;

    float light = clamp(vColor.r, 0.0, 1.0);
    int matCode = int(vColor.b * 255.0 + 0.5);
    float camDist = length(vLocalPos);
    vec3 viewDir = camDist > 0.001 ? (-vLocalPos / camDist) : vec3(0.0, 1.0, 0.0);

    // ─── 0. Volumetric Blizzard Smoke / Spindrift Mist (matCode 1..9) ───
    if (matCode < 10) {
        vec2 uv = clamp(vWorldXZ, 0.0, 1.0);
        float d = length(uv - vec2(0.5)) * 2.0;
        float radial = smoothstep(1.0, 0.12, d);
        if (radial <= 0.01) discard;

        float seed = float(matCode) * 3.71;
        float wisp = fbm(uv * 2.4 + vec2(seed, seed * 0.61));
        float detail = common_noise(uv * 5.2 - vec2(seed * 0.4, seed));
        float smoke = radial * smoothstep(0.18, 0.78, wisp * 0.75 + detail * 0.25);
        float mistAlpha = alpha * smoke;
        if (mistAlpha <= 0.01) discard;

        vec3 mistCol = applyLighting(vec3(0.90, 0.94, 0.99), 1.0, light);
        OutColor = vec4(mistCol, mistAlpha);
        return;
    }

    // ─── 1. Slim Translucent 3D Icicles (matCode 10..64) ───
    if (matCode < 65) {
        float v = clamp(vWorldXZ.y, 0.0, 1.0);
        float shade = mix(0.86, 1.0, clamp((vColor.b - 0.04) / 0.21, 0.0, 1.0));
        float centerSpec = 1.0 + (1.0 - abs(vWorldXZ.x - 0.5) * 2.0) * 0.10;
        vec3 iceBase = mix(vec3(0.97, 0.99, 1.0), vec3(0.78, 0.92, 1.0), smoothstep(0.05, 0.95, v));
        vec3 col = applyLighting(iceBase * centerSpec, shade, light);
        float tipFade = mix(0.92, 0.48, smoothstep(0.35, 1.0, v));
        OutColor = vec4(col, alpha * tipFade);
        return;
    }

    // ─── 2. Wind-Driven Side Snow on Leaves, Grass & Exposed Walls (matCode 65..119) ───
    if (matCode < 120) {
        vec2 pix = floor(vWorldXZ * 16.0);
        float gradY = clamp(vWorldXZ.y, 0.0, 1.0);
        float matNorm = clamp((vColor.b - 0.25) / 0.215, 0.0, 1.0);
        float cluster = fbm(vec2(pix.x * 0.34, vWorldXZ.y * 2.8 + matNorm * 2.7));
        float speck = hash12(pix + 17.31);
        float windBoost = (matNorm - 0.5) * 0.30;
        float threshold = mix(0.46, 0.94, gradY) - (progress - 0.5) * 0.22 - windBoost;
        if (cluster * 0.62 + speck * 0.38 < threshold) discard;

        float shade = mix(0.80, 0.98, matNorm);
        float softTone = 0.96 + 0.04 * common_noise(vWorldXZ * 4.0);
        OutColor = vec4(applyLighting(vec3(0.96, 0.98, 1.0) * softTone, shade, light), alpha * mix(0.96, 0.78, gradY));
        return;
    }

    // ─── 3. 3D Parallax Footprints (matCode 120..174) ───
    if (matCode < 175) {
        vec2 uv = clamp(vWorldXZ, 0.0, 1.0);
        if (!inFootprintBox(uv)) discard;

        float fpYaw = clamp((float(matCode) - 120.0) / 54.0, 0.0, 1.0) * 6.2831853;
        vec2 fwd = vec2(-sin(fpYaw), cos(fpYaw));
        vec2 right = vec2(-fwd.y, fwd.x);
        vec2 viewTS = vec2(dot(viewDir.xz, right), -dot(viewDir.xz, fwd));

        vec2 rayStep = (viewTS / max(abs(viewDir.y), 0.35)) * (0.24 / 6.0);
        vec2 bottomUV = uv - rayStep * 3.8;

        if (!inFootprintBox(bottomUV)) {
            vec2 dirWall = normalize(uv - vec2(0.5) + 1e-4);
            float lit = clamp(0.72 + 0.24 * dot(dirWall, normalize(vec2(-0.6, -0.7))), 0.50, 0.96);
            OutColor = vec4(applyLighting(vec3(0.75, 0.81, 0.91), lit, light), alpha * 0.96);
        } else {
            vec2 pix = floor(bottomUV * 8.0);
            float n = hash12(pix + 5.1);
            vec3 groundUnder = mix(vec3(0.38, 0.43, 0.36), vec3(0.50, 0.54, 0.48), n);
            OutColor = vec4(applyLighting(groundUnder, 0.84, light), alpha * 0.95);
        }
        return;
    }

    // ─── 4. Smooth Pillowy Curved Edge & Wall Feathering (matCode 175..244) ───
    if (matCode < 245) {
        if (progress < 0.18) discard;
        float t = clamp(vWorldXZ.y, 0.0, 1.0);
        // Match top-surface patchiness while snow is still building up so no premature outlines appear
        float edgeMask = 1.0;
        if (progress < 0.85) {
            float edgeField = fbm(vec2(vWorldXZ.x * 0.30, 0.37));
            float edgeDepth = progress * 1.42 - (1.0 - edgeField) * 0.88;
            if (edgeDepth <= 0.0) discard;
            edgeMask = smoothstep(0.0, 0.28, edgeDepth);
        }

        // Smooth continuous shading from top (1.0) down around curved lip (0.89) with zero facet seams
        float shade = mix(1.0, 0.88, smoothstep(0.05, 0.85, t));
        float wave = common_noise(vec2(vWorldXZ.x * 1.6, 3.7)) * 0.10;
        float softFade = 1.0 - smoothstep(0.76 + wave, 1.0, t);
        if (softFade <= 0.015) discard;

        float fluff = 0.97 + 0.03 * common_noise(vec2(vWorldXZ.x * 2.0, t * 2.5));
        vec3 snowCol = mix(vec3(0.96, 0.975, 1.0), vec3(0.985, 0.992, 1.0), 1.0 - smoothstep(0.0, 0.45, t)) * fluff;
        OutColor = vec4(applyLighting(snowCol, shade, light), alpha * softFade * edgeMask);
        return;
    }

    // ─── 5. Smooth Puffy Top Snow, Tree Leaf Tops (246) & Under-Tree Pixel Drift (247) ───
    if (matCode == 247) {
        // Crisp 16x16-per-block pixelated snow drifting under tree canopies (opaque specks, no blurry squares!)
        vec2 pix = floor(vWorldXZ * 16.0);
        float macro = fbm(pix * 0.085 + vec2(4.3, 9.1));
        float mid = common_noise(pix * 0.24 + vec2(17.2, 3.8));
        float speck = hash12(pix + 31.7);
        float organic = macro * 0.48 + mid * 0.32 + speck * 0.20;
        // progress encodes (globalProgress * continuousWindCanopyScore) smoothly interpolated across vertices
        float threshold = 1.04 - progress * 1.18;
        if (organic < threshold) discard;

        float shade = 0.94 + 0.06 * mid;
        vec3 snowPix = mix(vec3(0.93, 0.96, 1.0), vec3(1.0, 1.0, 1.0), speck * 0.55 + 0.35);
        OutColor = vec4(applyLighting(snowPix, shade, light), alpha);
        return;
    }

    bool isLeafTop = (matCode == 246);
    bool useParallax = matCode >= 252;
    vec2 sampleXZ = vWorldXZ;
    float heightVal = 0.5;
    float reliefShade = 1.0;

    if (camDist < 36.0) {
        heightVal = snowHeight(vWorldXZ);
        if (useParallax && progress > 0.16) {
            float nearMask = 1.0 - smoothstep(14.0, 36.0, camDist);
            vec2 pShift = (viewDir.xz / max(abs(viewDir.y), 0.34)) * ((1.0 - heightVal) * 0.075 * progress * nearMask);
            sampleXZ += pShift;
            heightVal = snowHeight(sampleXZ);
        }
        if (camDist < 26.0) {
            float eps = 0.16;
            float hx = snowHeight(sampleXZ + vec2(eps, 0.0)) - snowHeight(sampleXZ - vec2(eps, 0.0));
            float hz = snowHeight(sampleXZ + vec2(0.0, eps)) - snowHeight(sampleXZ - vec2(0.0, eps));
            float slope = clamp(hx * 0.60 + hz * 0.45, -0.28, 0.28);
            float nearMask = 1.0 - smoothstep(12.0, 26.0, camDist);
            reliefShade = 1.0 + slope * 0.28 * progress * nearMask;
        }
    }

    float field = fbm(sampleXZ * (isLeafTop ? 0.85 : 0.30));
    float microFluff = common_noise(sampleXZ * 2.1);
    float depth = progress * 1.42 - (1.0 - field) * (isLeafTop ? 1.15 : 0.88) + (microFluff - 0.5) * 0.14;

    if (depth <= 0.0) discard;

    float edgeSoftness = 1.0;
    if (progress < 0.85 || isLeafTop) {
        edgeSoftness = smoothstep(0.0, isLeafTop ? 0.36 : 0.28, depth);
        if (edgeSoftness <= 0.02) discard;
    }

    vec3 snowBase = mix(vec3(0.94, 0.965, 1.0), vec3(1.0, 1.0, 1.0), smoothstep(0.18, 0.78, heightVal));
    snowBase *= (0.975 + 0.025 * microFluff);

    OutColor = vec4(applyLighting(snowBase, clamp(reliefShade, 0.90, 1.08), light), alpha * edgeSoftness);
}
