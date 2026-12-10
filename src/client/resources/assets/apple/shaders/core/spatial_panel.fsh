#version 330

#moj_import <minecraft:dynamictransforms.glsl>

uniform sampler2D Sampler0;

in vec4 vertexColor;
in vec2 texCoord0;

out vec4 fragColor;

void main() {
    vec4 color = texture(Sampler0, texCoord0);
    if (color.a < 0.002) {
        discard;
    }
    vec4 straight = vec4(color.rgb / max(color.a, 0.0001), color.a);
    fragColor = straight * vertexColor * ColorModulator;
}
