#version 150

in vec2 Position;
in vec2 UV0;
in vec4 Color;
in float Weight;

uniform mat4 u_Proj;

out vec2 vUV;
out vec4 vColor;
out float vWeight;

void main() {
    gl_Position = u_Proj * vec4(Position, 0.0, 1.0);
    vUV = UV0;
    vColor = Color;
    vWeight = Weight;
}
