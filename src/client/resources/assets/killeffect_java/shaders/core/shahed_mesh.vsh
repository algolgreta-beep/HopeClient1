#version 330
#extension GL_ARB_separate_shader_objects : require

layout(std140) uniform ShahedCamera { mat4 ViewProj; };
layout(std140) uniform ShahedParams {
    mat4 WorldMat;
    mat4 pieces[12];
    int part;
    vec3 cameraLocal;
    vec3 lightDir;
    float ambient;
    float appear;
    float tau;
    float paint;
    float propAngle;
    float propBlur;
    vec4 scorch;
    vec4 crater;
    float debris;
    float glow;
    float seed;
};
layout(location = 0) in vec3 Position;
layout(location = 1) in vec3 Normal;
layout(location = 2) in vec4 Mat;
layout(location = 3) in vec3 Local;
layout(location = 0) out vec3 vPos;
layout(location = 1) out vec3 vNormal;
layout(location = 2) out vec4 vMat;
layout(location = 3) out vec3 vLocal;
layout(location = 4) out vec2 vUv;
void main() {
    vec3 p = Position;
    vec3 n = Normal;
    if (part != 2) {
        mat4 m = pieces[int(Mat.y + 0.5)];
        p = (m * vec4(p, 1.0)).xyz;
        n = mat3(m) * n;
    }
    vPos = p;
    vNormal = n;
    vMat = Mat;
    vLocal = Local;
    vUv = vec2(0.0);
    gl_Position = ViewProj * WorldMat * vec4(p, 1.0);
}
