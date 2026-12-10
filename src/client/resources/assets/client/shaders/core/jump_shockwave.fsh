#version 330
uniform sampler2D Scene;
uniform sampler2D DepthSampler;
layout(std140) uniform Shockwave {
    mat4 InvViewProj;
    vec4 Circle;    // camera-relative xyz, world radius
    vec4 Params;    // thickness, strength
    vec4 RingColor;
};
in vec2 texCoord;
out vec4 fragColor;
const float REFRACT_BASE = 0.04;
const float OCCLUDE_BIAS = 0.05;

void main() {
    vec2 uv = texCoord;
    vec3 base = texture(Scene, uv).rgb;
    vec2 ndc = uv * 2.0 - 1.0;
    vec4 farWorld = InvViewProj * vec4(ndc, 1.0, 1.0);
    farWorld.xyz /= farWorld.w;
    vec3 rayDir = normalize(farWorld.xyz);
    if (abs(rayDir.y) < 1e-4) { fragColor = vec4(base, 1.0); return; }
    float t = Circle.y / rayDir.y;
    if (t <= 0.0) { fragColor = vec4(base, 1.0); return; }
    vec3 hit = rayDir * t;
    float d = length(hit.xz - Circle.xz);
    float ringDist = abs(d - Circle.w);
    if (Params.x <= 0.0001 || ringDist >= Params.x) { fragColor = vec4(base, 1.0); return; }
    float depth = texture(DepthSampler, uv).r;
    if (depth < 1.0) {
        vec4 sceneW = InvViewProj * vec4(ndc, depth * 2.0 - 1.0, 1.0);
        sceneW.xyz /= sceneW.w;
        float sceneDist = length(sceneW.xyz);
        if (t > sceneDist + max(OCCLUDE_BIAS, sceneDist * 0.005)) {
            fragColor = vec4(base, 1.0); return;
        }
    }
    float band = 1.0 - ringDist / Params.x;
    float refrProfile = band * band;
    float glowProfile = refrProfile * refrProfile;
    float refr = REFRACT_BASE * refrProfile * Params.y;
    vec2 grad = vec2(dFdx(d), dFdy(d));
    float glen = length(grad);
    vec2 distortion = vec2(0.0);
    if (glen > 1e-6) distortion = grad / glen * refr * sign(d - Circle.w);
    vec2 finalUv = clamp(uv + distortion, 0.0, 1.0);
    vec3 refracted = texture(Scene, finalUv).rgb;
    vec3 glow = RingColor.rgb * (glowProfile * RingColor.a);
    fragColor = vec4(refracted + glow, 1.0);
}
