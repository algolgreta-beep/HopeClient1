#version 330

layout(std140) uniform SnowTerrain {
    mat4 uClip;
    vec4 uOffset;
    vec4 uTint;
    vec4 uSun;
    vec4 uMaterial;
    vec4 uOrigin;
};

in vec3 surfacePosition;
in vec3 surfaceNormal;
in vec3 cameraRelative;
in vec2 surfaceLight;
out vec4 fragColor;

float hash(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.yzx + 33.33);
    return fract((p.x + p.y) * p.z);
}

void main() {
    float distanceFade = 1.0 - smoothstep(uMaterial.x - 10.0, uMaterial.x, length(cameraRelative.xz));
    float coverage = distanceFade * uMaterial.w;
    if (coverage <= 0.0 || (coverage < 1.0 && hash(floor(surfacePosition * 90.0)) >= coverage)) discard;
    vec3 normal = normalize(surfaceNormal);
    vec3 sun = normalize(uSun.xyz);
    vec3 view = normalize(-cameraRelative);
    float daylight = clamp(surfaceLight.x, 0.0, 1.0);
    float blockLight = clamp(surfaceLight.y, 0.0, 1.0);
    float diffuse = max(dot(normal, sun), 0.0);
    float ambient = 0.30 + daylight * 0.48 + blockLight * 0.25;
    float facing = 0.66 + 0.34 * max(normal.y, 0.0);
    float grain = hash(floor(surfacePosition * 64.0));
    vec3 shade = mix(vec3(0.66, 0.76, 0.90), vec3(1.0), diffuse);
    vec3 color = uTint.rgb * shade * (ambient + daylight * diffuse * 0.20) * facing;
    color *= 0.985 + grain * 0.03;
    vec3 halfDirection = normalize(sun + view);
    float sparkle = pow(max(dot(normal, halfDirection), 0.0), 48.0);
    float crystals = smoothstep(0.988, 1.0, grain);
    color += uTint.rgb * sparkle * uMaterial.y * daylight * (0.12 + crystals * 0.8);
    fragColor = vec4(color, 1.0);
}
