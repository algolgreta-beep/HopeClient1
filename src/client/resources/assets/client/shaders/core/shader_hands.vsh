#version 330
out vec2 texCoord;
const vec2 P[6] = vec2[6](vec2(-1,-1), vec2(1,-1), vec2(1,1), vec2(-1,-1), vec2(1,1), vec2(-1,1));
void main() {
    vec2 p = P[gl_VertexID];
    texCoord = p * 0.5 + 0.5;
    gl_Position = vec4(p, 0.0, 1.0);
}
