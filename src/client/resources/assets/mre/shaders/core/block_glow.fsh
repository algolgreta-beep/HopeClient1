#version 410 core

// Bloomed wireframe for the selected block.
//
// Every edge arrives as a camera facing ribbon with a short tapered overlap
// at each corner. The fragment measures distance from the edge segment and
// shades it with two gaussians: a narrow near-white
// core and a wide tinted halo. Because the falloff is measured from the segment
// and the ribbons blend additively, three ribbons meeting in a corner add up the
// way a real blur of a wireframe would, brighter at the corners.
//
// Faces (vColor.b > 0.5) are a faint tint that brightens towards their rim.

layout(std140) uniform BlockGlowData {
    vec4 CoreColor;   // rgb: core tint,  a: core strength
    vec4 GlowColor;   // rgb: halo tint,  a: halo strength
    vec4 Shape;       // x: ribbon half width, y: core sigma, z: halo sigma, w: time in seconds
    vec4 Motion;      // x: sweep strength, y: sweep speed, z: pulse strength, w: fill alpha
    vec4 BoundsMin;   // xyz: camera relative envelope min
    vec4 BoundsSize;  // xyz: envelope size
};

in vec4 vColor;
in vec2 vUV;
in vec3 vWorldPos;

out vec4 fragColor;

float gaussian(float dist, float sigma) {
    float s = max(sigma, 1e-4);
    return exp(-(dist * dist) / (2.0 * s * s));
}

void main() {
    float boxAlpha = vColor.a;
    float time = Shape.w;

    vec3 local = (vWorldPos - BoundsMin.xyz) / max(BoundsSize.xyz, vec3(1e-3));
    local = clamp(local, 0.0, 1.0);

    // A shine that runs diagonally through the block and rests between passes.
    float diagonal = dot(local, vec3(0.57735));
    float cycle = fract(time * Motion.y * 0.32);
    float sweepCenter = cycle * 3.4 - 0.8;
    float sweep = exp(-pow((diagonal - sweepCenter) * 2.4, 2.0)) * Motion.x;

    // Slow breathing of the halo.
    float pulse = 1.0 + sin(time * 2.1) * 0.5 * Motion.z;

    if (vColor.b < 0.5) {
        float halfWidth = max(Shape.x, 1e-3);
        float across = (vColor.r * 2.0 - 1.0) * halfWidth;
        float beyond = max(0.0, max(-vUV.x, -vUV.y));
        float dist = length(vec2(beyond, across));
        float overlap = min(halfWidth * 1, 0.12);
        float endFade = 1.0 - smoothstep(0.0, overlap, beyond);

        // Both layers are forced to zero before the ribbon border so no straight
        // cut can ever show, whatever the sigma settings are.
        float border = 1.0 - smoothstep(halfWidth * 0.55, halfWidth, dist);
        // В углу сходятся 2-3 ленты и аддитивно складываются в яркое пятно. Гасим каждую ленту
        // к её концам, чтобы сумма в углу совпадала с яркостью самого ребра.
        float endDist = min(vUV.x, vUV.y);
        float cornerBlend = mix(0.42, 1.0, smoothstep(0.0, max(halfWidth, 0.1), endDist));
        float core = gaussian(dist, Shape.y) * border * endFade * cornerBlend;
        float halo = gaussian(dist, Shape.z) * border * endFade * cornerBlend;

        float haloStrength = halo * GlowColor.a * pulse * (1.0 + sweep * 0.7);
        float coreStrength = core * CoreColor.a * (1.0 + sweep * 1.1);

        vec3 color = GlowColor.rgb * haloStrength + CoreColor.rgb * coreStrength;

        float alpha = clamp(coreStrength * 0.85 + haloStrength * 1, 0.0, 1.0);
        fragColor = vec4(color * boxAlpha, alpha * boxAlpha);
    } else {
        vec2 st = vUV;
        float rimDistance = min(min(st.x, 1.0 - st.x), min(st.y, 1.0 - st.y));
        float rim = pow(clamp(1.0 - rimDistance * 2.0, 0.0, 1.0), 3.5);

        float strength = Motion.w * (0.40 + rim * 0.60 + sweep * 0.35) * boxAlpha;
        vec3 color = mix(GlowColor.rgb, CoreColor.rgb, rim * 0.35);
        fragColor = vec4(color * strength, strength * 0.8);
    }
}
