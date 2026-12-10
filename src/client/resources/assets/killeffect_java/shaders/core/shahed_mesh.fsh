#version 330
#extension GL_ARB_separate_shader_objects : require

// 1.21.11: рисуется пайплайном через VertexBatch; юниформы 1.21.4 собраны в блок ShahedParams
// (пишет ShahedStrike), ProjMat/ModelViewMat — ванильные Projection/DynamicTransforms.

layout(std140) uniform ShahedParams {
    mat4 WorldMat;
    mat4 pieces[12];
    int part;
    vec3 cameraLocal;
    vec3 lightDir;
    float ambient;     // свет неба на месте: днём 1, ночью меньше
    float appear;      // 0..1: дрон проявляется вдали точечным растром
    float tau;         // секунд после взрыва; < 0 — ещё летит
    float paint;       // 0 — чёрная «Герань-2», 1 — серая
    float propAngle;
    float propBlur;    // на сколько радиан смазана лопасть за кадр
    vec4 scorch;       // x, z середины пятна, радиус, непрозрачность
    vec4 crater;       // x, z середины воронки, радиус, непрозрачность
    float debris;      // 0..1: грунт из воронки долетел и лёг
    float glow;        // отсвет огня на земле
    float seed;
};

// «Шахед». Матовая «Герань»: угольно-чёрная или серая, швы панелей, элевоны на крыле, лючок на
// спине. После взрыва обломки обрываются рваным краем (крыло — по |z| = CUT_Z, хвост — по
// x = CUT_X), края тлеют, обшивка в копоти. Винт — размытый диск; когда мотор встаёт,
// проступают лопасти. Земля: воронка (чаша с рваной кромкой, вал свежего грунта, гарь и угли на
// дне), выброс грунта лучами и комья вокруг, копоть пятном и отсвет огня. Трещины на блоках под
// ней — ванильные (ShahedScar), поэтому копоть и воронка полупрозрачные.
//
// part 0 — дрон и обломки, непрозрачные; part 1 — винт, premultiplied; part 2 — земля, premultiplied.

layout(location = 0) in vec3 vPos;
layout(location = 1) in vec3 vNormal;
layout(location = 2) in vec4 vMat;
layout(location = 3) in vec3 vLocal;
layout(location = 4) in vec2 vUv;


layout(location = 0) out vec4 fragColor;

const float PI = 3.14159265;
const float CUT_Z = 0.8;
const float CUT_X = -1.1;
const float HUB = 0.075;
const float PROP_RADIUS = 0.39;

float hash11(float p) {
    p = fract(p * 0.1031);
    p *= p + 33.33;
    p *= p + p;
    return fract(p);
}

float hash21(vec2 p) {
    vec3 q = fract(vec3(p.xyx) * 0.1031);
    q += dot(q, q.yzx + 33.33);
    return fract((q.x + q.y) * q.z);
}

float hash31(vec3 p) {
    p = fract(p * 0.1031);
    p += dot(p, p.zyx + 31.32);
    return fract((p.x + p.y) * p.z);
}

float p_noise2(vec2 p) {
    vec2 i = floor(p), f = fract(p);
    vec2 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(hash21(i), hash21(i + vec2(1.0, 0.0)), u.x),
               mix(hash21(i + vec2(0.0, 1.0)), hash21(i + vec2(1.0, 1.0)), u.x), u.y);
}

float p_noise3(vec3 p) {
    vec3 i = floor(p), f = fract(p);
    vec3 u = f * f * (3.0 - 2.0 * f);
    return mix(mix(mix(hash31(i), hash31(i + vec3(1, 0, 0)), u.x),
                   mix(hash31(i + vec3(0, 1, 0)), hash31(i + vec3(1, 1, 0)), u.x), u.y),
               mix(mix(hash31(i + vec3(0, 0, 1)), hash31(i + vec3(1, 0, 1)), u.x),
                   mix(hash31(i + vec3(0, 1, 1)), hash31(i + vec3(1, 1, 1)), u.x), u.y), u.z);
}

float fbm2(vec2 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 4; i++) {
        v += a * p_noise2(p);
        p = p * 2.03 + 17.1;
        a *= 0.5;
    }
    return v / 0.9375;
}

float fbm3(vec3 p) {
    float v = 0.0, a = 0.5;
    for (int i = 0; i < 3; i++) {
        v += a * p_noise3(p);
        p = p * 2.07 + 11.3;
        a *= 0.5;
    }
    return v / 0.875;
}

/** Тонкая линия: d — расстояние до неё в метрах, w — полуширина; сглажена по пикселю. */
float seam(float d, float w) {
    float aa = fwidth(d) * 1.2 + 1.0e-5;
    return 1.0 - smoothstep(w, w + aa, abs(d));
}

/** Швы панелей в осях дрона. */
float panels(vec3 l, float material) {
    float lines = 0.0;
    if (material < 1.5 || material > 3.5) {
        // стыки отсеков: обтекатель БЧ, баки, мотор
        lines = max(lines, seam(l.x - 1.27, 0.004));
        lines = max(lines, seam(l.x - 0.55, 0.003));
        lines = max(lines, seam(l.x + 0.35, 0.003));
        lines = max(lines, seam(l.x + 1.1, 0.004));
        // лючок на спине
        if (l.y > 0.12) {
            float box = max(abs(l.x - 0.2) - 0.22, abs(l.z) - 0.1);
            lines = max(lines, seam(box, 0.003));
        }
    } else if (material < 2.5) {
        // элевоны: петля вдоль задней кромки и торцы
        float az = abs(l.z);
        if (az > 0.42 && az < 1.13) lines = max(lines, seam(l.x + 1.27, 0.003));
        if (l.x < -1.27) {
            lines = max(lines, seam(az - 0.42, 0.003));
            lines = max(lines, seam(az - 1.13, 0.003));
        }
        // стык консоли с центропланом
        lines = max(lines, seam(az - 0.32, 0.003) * 0.6);
    }
    return lines;
}

vec3 paintColor(float material) {
    vec3 base = mix(vec3(0.05, 0.053, 0.057), vec3(0.55, 0.57, 0.57), paint);
    if (material < 0.5) return base;
    if (material < 1.5) return base * mix(1.12, 0.96, paint);
    if (material < 2.5) return base;
    if (material < 3.5) return base * 0.96;
    // мотор и кок винта — тёмный металл
    return mix(vec3(0.07, 0.07, 0.075), vec3(0.2, 0.2, 0.21), paint);
}

/** Освещение матовой краски: небо сверху, солнце, слабый блик. */
vec3 shade(vec3 base, vec3 n, vec3 v, float gloss) {
    float sun = max(dot(n, lightDir), 0.0);
    float sky = 0.55 + 0.45 * n.y;
    vec3 h = normalize(lightDir + v);
    float spec = pow(max(dot(n, h), 0.0), 20.0) * gloss;
    float rim = pow(1.0 - max(dot(n, v), 0.0), 3.0) * 0.08;
    return (base * (0.4 * sky + 0.8 * sun) + vec3(spec + rim * 0.5)) * ambient;
}

void drone() {
    if (appear < 1.0 && hash21(gl_FragCoord.xy) > appear) discard;
    float material = vMat.x;
    int piece = int(vMat.y + 0.5);
    bool torn = tau >= 0.0;

    // расстояние до рваного края, м
    float edge = 1.0;
    if (torn) {
        if (piece == 1 || piece == 2) {
            float jag = (p_noise2(vec2(vLocal.x * 8.0, seed * 31.0 + float(piece) * 5.0)) - 0.5) * 0.16
                    + (p_noise2(vec2(vLocal.x * 30.0, seed * 7.0 + float(piece))) - 0.5) * 0.04;
            float d = abs(vLocal.z) - (CUT_Z + jag);
            if (d < 0.0) discard;
            edge = d;
        } else if (piece == 3) {
            float around = atan(vLocal.y, vLocal.z);
            float jag = (p_noise2(vec2(around * 2.5 + 7.0, seed * 17.0)) - 0.5) * 0.15
                    + (p_noise2(vec2(around * 9.0, seed * 3.0)) - 0.5) * 0.04;
            float d = (CUT_X + jag) - vLocal.x;
            if (d < 0.0) discard;
            edge = d;
        } else if (piece >= 4) {
            edge = (1.0 - vMat.z) * 0.06;
        }
    }

    vec3 v = normalize(cameraLocal - vPos);
    vec3 n = normalize(vNormal);
    // изнанка разорванной обшивки — тоже к камере, но темнее
    float inside = 0.0;
    if (dot(n, v) < 0.0) {
        n = -n;
        inside = torn ? 1.0 : 0.0;
    }
    vec3 base = paintColor(material);
    // неровная матовая краска: пятна, пыль
    base *= 0.9 + 0.2 * p_noise3(vLocal * 5.0 + 3.0);
    float lines = panels(vLocal, material);
    // на чёрном швы видны потёртым краем, на сером — тенью
    base = mix(base, mix(base + 0.03, base * 0.55, paint), lines);
    float gloss = mix(0.1, 0.22, paint) * (material > 3.5 ? 2.0 : 1.0);
    vec3 col = shade(base, n, v, gloss);

    if (torn && piece >= 1) {
        float heat = exp(-tau / (1.0 + 0.7 * hash11(float(piece) * 3.7 + seed)));
        float soot = smoothstep(0.35, 0.75, fbm3(vLocal * 7.0 + float(piece) * 1.7));
        col *= mix(1.0, 0.25, min(1.0, tau * 5.0) * (0.45 + 0.55 * soot));
        col *= 1.0 - 0.6 * inside;
        float ember = exp(-edge / 0.045) * heat;
        float flicker = 0.7 + 0.3 * p_noise2(vec2(tau * 11.0, (vLocal.x + vLocal.z) * 12.0));
        col += vec3(1.0, 0.33, 0.06) * ember * 1.8 * flicker + vec3(1.0, 0.78, 0.45) * pow(ember, 4.0) * heat;
        // обшивка тлеет пятнами, пока горячая
        float spots = smoothstep(0.72, 0.9, p_noise3(vLocal * 14.0 + seed * 9.0)) * heat * heat;
        col += vec3(1.0, 0.3, 0.05) * spots * 0.8 * flicker;
    }
    fragColor = vec4(col, 1.0);
}

void propeller() {
    if (appear < 1.0 && hash21(gl_FragCoord.xy) > appear) discard;
    float r = length(vLocal.yz);
    float rn = clamp((r - HUB) / (PROP_RADIUS - HUB), 0.0, 1.0);
    float theta = atan(vLocal.y, vLocal.z);
    // лопасть шире у втулки, к концу сужается; две лопасти — период π
    float w = mix(0.36, 0.13, rn);
    float b = min(propBlur, PI - w);
    float ph = mod(theta - propAngle + b, PI) - b;
    float edgeSoft = 0.02 + 0.1 * b / PI;
    float inBlade = smoothstep(-b - edgeSoft, -b + edgeSoft, ph) * (1.0 - smoothstep(w - edgeSoft, w + edgeSoft, ph));
    float alpha = inBlade * w / (w + b);
    alpha *= 1.0 - smoothstep(0.93, 1.0, rn);
    // на размытом диске — тонкое кольцо по концам лопастей, как на видео
    float spinning = b / PI;
    float ring = smoothstep(0.86, 0.93, rn) * (1.0 - smoothstep(0.93, 0.99, rn)) * 0.22 * spinning;
    alpha = clamp(max(alpha, ring) * mix(1.0, 0.85, spinning), 0.0, 1.0);
    vec3 col = mix(vec3(0.04), vec3(0.16), paint) * (0.5 + 0.5 * ambient);
    if (tau >= 0.0) col *= 0.6;
    fragColor = vec4(col * alpha, alpha);
}

/** Слой поверх: below — premultiplied, col — без. */
vec4 over(vec4 below, vec3 col, float a) {
    return vec4(col * a + below.rgb * (1.0 - a), a + below.a * (1.0 - a));
}

/**
 * Комья грунта вокруг воронки: по одному в части ячеек сетки, от кромки до трёх радиусов, вдали
 * реже и мельче. Возвращает покрытие; lit — где на коме свет (−1 — теневой бок, 1 — к солнцу).
 */
float clods(vec2 c, float radius, out float lit) {
    const float CELL = 0.3;
    lit = 0.0;
    vec2 cell = floor(c / CELL);
    vec2 sun = normalize(lightDir.xz + vec2(1.0e-4));
    float best = 0.0;
    for (int j = -1; j <= 1; j++) {
        for (int i = -1; i <= 1; i++) {
            vec2 id = cell + vec2(float(i), float(j));
            vec2 center = (id + 0.2 + 0.6 * vec2(hash21(id + seed * 37.0), hash21(id * 1.7 + seed * 11.0))) * CELL;
            float far = length(center) / radius;
            float chance = smoothstep(0.9, 1.15, far) * (1.0 - smoothstep(1.5, 3.2, far)) * 0.7;
            if (hash21(id * 2.3 + seed * 5.0) > chance) continue;
            float size = mix(0.035, 0.085, hash21(id * 3.1 + seed)) * mix(1.0, 0.6, smoothstep(1.2, 3.0, far));
            vec2 off = (c - center) / size;
            float k = 1.0 - smoothstep(0.7, 1.0, length(off));
            if (k > best) {
                best = k;
                lit = clamp(dot(off, sun), -1.0, 1.0);
            }
        }
    }
    return best;
}

void ground() {
    if (tau < 0.0) discard;
    // ---- копоть: пятно с рваным краем и лучами от середины
    vec2 q = vPos.xz - scorch.xy;
    float r = length(q) / scorch.z;
    float n = fbm2(q * 1.3 + seed * 7.0);
    float edge = r + (n - 0.5) * 0.6;
    float burnt = 1.0 - smoothstep(0.5, 1.0, edge);
    float around = atan(q.y, q.x);
    float streaks = p_noise2(vec2(around * 4.0, seed * 11.0)) * (1.0 - smoothstep(0.6, 1.4, edge));
    burnt = max(burnt, streaks * 0.5 * (1.0 - smoothstep(0.9, 1.4, edge)));
    // копоть полупрозрачная: сквозь неё видны блоки и трещины на них
    vec4 layer = over(vec4(0.0), vec3(0.025, 0.021, 0.018), burnt * scorch.w * 0.72);

    // ---- воронка: радиус по кругу рваный
    vec2 c = vPos.xz - crater.xy;
    float dist = length(c);
    vec2 dir = c / max(dist, 1.0e-4);
    float radius = crater.z * (0.85 + 0.3 * fbm2(dir * 1.8 + seed * 13.0));
    float rr = dist / radius;
    float grain = fbm2(c * 7.0 + seed * 3.0);
    // свежий сырой грунт, темнее дёрна
    vec3 soil = vec3(0.36, 0.27, 0.19) * (0.75 + 0.5 * grain) * ambient;

    // выброс: грунт лёг лучами, дальше всего — до двух с половиной радиусов
    float reach = 1.4 + 1.1 * fbm2(dir * 3.0 + seed * 21.0);
    float blanket = (1.0 - smoothstep(reach * 0.55, reach, rr))
            * smoothstep(0.35, 0.6, fbm2(c * 3.5 + seed * 17.0) + 0.25 * (1.0 - rr / reach));
    layer = over(layer, soil * 0.9, blanket * debris * crater.w * 0.85);

    // чаша глубиной 0.5 м и вал по кромке: наклон по радиусу (+ — вверх наружу) даёт ложную нормаль
    float bowl = rr < 1.0 ? 2.0 * 0.5 * rr / radius : 0.0;
    float u = (rr - 1.05) / 0.22;
    float lip = 0.13 * exp(-u * u);
    float slope = bowl - 2.0 * u / 0.22 * lip / radius;
    vec3 nrm = normalize(vec3(-slope * dir.x, 1.0, -slope * dir.y));
    float shade = (0.45 * (0.55 + 0.45 * nrm.y) + 0.8 * max(dot(nrm, lightDir), 0.0))
            / (0.45 + 0.8 * max(lightDir.y, 0.0));
    float inside = 1.0 - smoothstep(0.95, 1.02, rr);
    float rim = (1.0 - smoothstep(1.0, 1.35, rr)) * (1.0 - inside);
    // на дне — гарь, по стенкам — сырой грунт; в глубине темнее
    float charred = 1.0 - smoothstep(0.1, 0.8, rr + (grain - 0.5) * 0.4);
    vec3 wall = mix(soil * 0.62, vec3(0.03, 0.027, 0.025) * ambient, charred) * mix(0.5, 1.0, smoothstep(0.0, 0.95, rr));
    layer = over(layer, wall * shade, inside * crater.w * 0.75);
    layer = over(layer, soil * shade, rim * crater.w * 0.8);

    // комья: у солнца светлее, с теневой стороны темнее
    float clodLit;
    float clod = clods(c, crater.z, clodLit);
    layer = over(layer, soil * 0.8 * (0.75 + 0.45 * clodLit), clod * debris * crater.w);

    // угли: по пятну и на дне воронки, тлеют и гаснут
    float ember = smoothstep(0.74, 0.86, p_noise2(q * 5.5 + seed * 13.0)) * (1.0 - smoothstep(0.15, 0.7, edge))
            * (1.0 - 0.8 * inside) * (0.25 + 0.75 * exp(-tau / 1.3)) * exp(-tau / 6.0);
    ember += smoothstep(0.8, 0.9, p_noise2(c * 9.0 + seed * 5.0)) * charred * inside * 0.6 * (0.3 + 0.7 * exp(-tau / 1.2)) * exp(-tau / 5.0);
    ember *= crater.w * (0.7 + 0.3 * p_noise2(vec2(tau * 7.0, q.x * 3.0 + q.y * 2.0)));
    // отсвет огня: в первый миг — вспышка шире
    float flash = exp(-tau / 0.08);
    float pool = exp(-dot(q, q) / mix(7.0, 14.0, flash)) * glow;
    vec3 emit = vec3(1.0, 0.36, 0.08) * ember * 1.6 + vec3(1.0, 0.52, 0.2) * pool * 0.55;
    fragColor = vec4(layer.rgb + emit, layer.a);
}

void main() {
    if (part == 0) drone();
    else if (part == 1) propeller();
    else ground();
}
