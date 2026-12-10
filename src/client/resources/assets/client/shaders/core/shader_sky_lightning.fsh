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
#define uTime screenTimeOpacity.z
#define uAlpha screenTimeOpacity.w
#define uColor primaryColor.rgb
#define uSpeed params.y
#define uScale (params.z * 4.5)
#define uIntensity params.w
vec3 skyRay() { return normalize(skyDir); }

float hash(float n) { return fract(sin(n) * 43758.5453123); }

float noise(vec3 x) {
    vec3 p = floor(x);
    vec3 f = fract(x);
    f = f*f*(3.0-2.0*f);
    float n = p.x + p.y*157.0 + 113.0*p.z;
    return mix(mix(mix(hash(n+0.0), hash(n+1.0), f.x),
                   mix(hash(n+157.0), hash(n+158.0), f.x), f.y),
               mix(mix(hash(n+113.0), hash(n+114.0), f.x),
                   mix(hash(n+270.0), hash(n+271.0), f.x), f.y), f.z);
}

float fbm(vec3 p) {
    float v = 0.0;
    float a = 0.5;
    vec3 shift = vec3(100.0);
    for (int i = 0; i < 4; ++i) {
        v += a * noise(p);
        p = p * 2.0 + shift;
        a *= 0.5;
    }
    return v;
}

void main() {
    vec3 rayW = skyRay();

    vec2 skyUV = vec2(atan(rayW.z, rayW.x), rayW.y / (length(rayW.xz) + 1e-5));

    vec3 cloudPos = rayW * uScale;
    cloudPos.y += uTime * uSpeed * 0.12;
    cloudPos.x += uTime * uSpeed * 0.06;
    float cloudNoise = fbm(cloudPos);

    vec3 baseBg = uColor * 0.08;
    vec3 cloudColor = mix(baseBg, uColor * 0.32, cloudNoise);

    float timeScale = uTime * uSpeed * 1.3;
    float strikeInterval = floor(timeScale);
    float strikeTime = fract(timeScale);

    float hasStrike = step(0.3, hash(strikeInterval * 19.45));
    float strikeX = (hash(strikeInterval * 37.89) - 0.5) * 3.14159 * 1.3;

    float flash = 0.0;
    if (hasStrike > 0.5) {
        if (strikeTime < 0.08) flash = strikeTime / 0.08;
        else if (strikeTime < 0.16) flash = 1.0 - (strikeTime - 0.08) / 0.08;
        else if (strikeTime < 0.22) flash = 0.0;
        else if (strikeTime < 0.32) flash = (strikeTime - 0.22) / 0.1;
        else flash = 1.0 - (strikeTime - 0.32) / 0.68;
    }
    flash = clamp(flash, 0.0, 1.0) * uIntensity * 14.0;

    vec3 boltColor = vec3(0.0);
    if (flash > 0.05 && skyUV.y > -0.3) {
        float boltJagged = (fbm(vec3(skyUV.y * 3.5, strikeInterval, 0.0)) - 0.5) * 0.7;
        float branch = (fbm(vec3(skyUV * 5.5, strikeInterval + 2.0)) - 0.5) * 0.3;
        float distToBolt = abs(skyUV.x - strikeX - boltJagged - branch);

        float core = exp(-180.0 * distToBolt);
        float glow = exp(-18.0 * distToBolt);
        float verticalFade = smoothstep(-0.4, 0.1, skyUV.y) * (1.0 - smoothstep(0.6, 3.2, skyUV.y));

        boltColor = vec3(0.96, 0.98, 1.0) * (core * 6.5 + glow * 2.0) * flash * verticalFade;
    }

    vec3 finalColor = cloudColor + (uColor * flash * 0.5 * (1.0 - cloudNoise * 0.6));
    finalColor += boltColor;
    finalColor = mix(vec3(0.003, 0.003, 0.01), finalColor, uAlpha);

    fragColor = vec4(finalColor, uAlpha);
}
