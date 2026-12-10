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
uniform sampler2D Scene;
#define ScreenSize vec2(textureSize(Scene, 0))
#define GlassColor vec4(vertexColor.rgb, 0.0)
#define GlassShape vec4(0.03, 1.4, 0.55, 0.12)

vec3 behind(vec2 uv)
{
    vec2 px = 1.6 / ScreenSize;
    vec3 sum = vec3(0.0);
    for (int x = -1; x <= 1; x++)
    {
        for (int y = -1; y <= 1; y++)
        {
            sum += texture(Scene, clamp(uv + vec2(float(x), float(y)) * px, vec2(0.0), vec2(1.0))).rgb;
        }
    }
    return sum / 9.0;
}

void main()
{
    vec4 skin = texture(Sampler0, skinUv);
    if (skin.a < 0.1 || tint.a < GlassColor.w)
    {
        discard;
    }
    vec3 n = normalize(viewNormal);
    vec3 v = normalize(-viewPos);
    if (dot(n, v) < 0.0)
    {
        n = -n;
    }
    float fres = pow(1.0 - clamp(dot(n, v), 0.0, 1.0), 3.0);
    vec2 uv = gl_FragCoord.xy / ScreenSize;
    vec2 off = n.xy * GlassShape.x;
    vec3 refr = vec3(behind(uv + off).r, behind(uv + off * 1.1).g, behind(uv + off * 1.2).b);
    vec3 c = refr * mix(vec3(1.0), GlassColor.rgb * 0.9 + 0.35, 0.35);
    c = mix(c, skin.rgb, GlassShape.w);
    c += GlassColor.rgb * fres * GlassShape.y;
    vec3 light = normalize(vec3(0.35, 0.8, 0.45));
    float spec = pow(max(dot(reflect(-v, n), light), 0.0), 40.0);
    c += vec3(0.9, 0.95, 1.0) * spec * GlassShape.z;
    fragColor = vec4(c, tint.a * mix(0.82, 1.0, fres));
}
