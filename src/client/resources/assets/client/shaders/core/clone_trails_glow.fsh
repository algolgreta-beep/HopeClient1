#version 330
uniform sampler2D Sampler0;
in vec2 texCoord0;
in vec4 vertexColor;
in vec3 viewPosition;
out vec4 fragColor;
#define skinUv texCoord0
#define tint vertexColor
#define viewPos viewPosition
#define viewNormal normalize(cross(dFdx(viewPosition), dFdy(viewPosition)))

void main()
{
    if (texture(Sampler0, skinUv).a < 0.1)
    {
        discard;
    }
    vec3 n = normalize(viewNormal);
    vec3 v = normalize(-viewPos);
    float fres = pow(1.0 - clamp(abs(dot(n, v)), 0.0, 1.0), 3.0);
    float w = tint.a * (0.25 + 0.75 * pow(fres, 0.6));
    fragColor = vec4(w, w, w, 1.0);
}
