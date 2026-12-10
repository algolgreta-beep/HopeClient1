#version 150

in vec2 Position;
in vec2 Local;
in vec4 Params;
in vec4 Fill;
in vec4 Border;
in float Soft;

uniform mat4 u_Proj;

out vec2 vLocal;
out vec4 vParams;
out vec4 vFill;
out vec4 vBorder;
out float vSoft;

void main() {
    gl_Position = u_Proj * vec4(Position, 0.0, 1.0);
    vLocal = Local;
    vParams = Params;
    vFill = Fill;
    vBorder = Border;
    vSoft = Soft;
}
