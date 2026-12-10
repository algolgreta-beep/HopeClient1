#version 330

layout(std140) uniform SnowTerrain {
    mat4 uClip;
    vec4 uOffset;
    vec4 uTint;
    vec4 uSun;
    vec4 uMaterial;
    vec4 uOrigin;
};

in vec3 Position;
in vec4 Color;
in vec3 Normal;
out vec3 surfacePosition;
out vec3 surfaceNormal;
out vec3 cameraRelative;
out vec2 surfaceLight;

void main() {
    cameraRelative = Position + uOffset.xyz;
    surfacePosition = Position + uOrigin.xyz;
    surfaceNormal = Normal;
    surfaceLight = Color.rg;
    gl_Position = uClip * vec4(cameraRelative, 1.0);
}
