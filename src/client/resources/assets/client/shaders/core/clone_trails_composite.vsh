#version 330
out vec2 uv;
void main() {
    vec2 positions[6] = vec2[](vec2(-1,-1), vec2(1,-1), vec2(1,1),
                               vec2(-1,-1), vec2(1,1), vec2(-1,1));
    vec2 p = positions[gl_VertexID];
    uv = p * 0.5 + 0.5;
    gl_Position = vec4(p, 0, 1);
}
