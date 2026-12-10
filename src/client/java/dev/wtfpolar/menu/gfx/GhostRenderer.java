package dev.wtfpolar.menu.gfx;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferByte;
import java.nio.ByteBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.LoggerFactory;

public final class GhostRenderer {
   private static final int MASK = 1024;
   private static final int FIELD = 256;
   public static final float FILL = 0.75F;
   private static final String FS = "#version 330 core\nin vec2 vPos;\nout vec4 frag;\nuniform sampler2D uMask;\nuniform sampler2D uField;\nuniform vec2 uCenter;\nuniform float uSize;\nuniform float uAngle;\nuniform float uTime;\nuniform float uMelt;\nuniform float uAlpha;\nfloat hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\nfloat noise(vec2 p) {\n    vec2 i = floor(p); vec2 f = fract(p); vec2 u = f * f * (3.0 - 2.0 * f);\n    return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);\n}\nfloat fbm(vec2 p) {\n    float v = 0.0; float a = 0.5;\n    for (int i = 0; i < 5; i++) { v += a * noise(p); p *= 2.03; a *= 0.5; }\n    return v;\n}\nvec2 field(vec2 uv) { return texture(uField, uv).rg; }\nvoid main() {\n    vec2 d = vPos - uCenter;\n    float c = cos(-uAngle); float s = sin(-uAngle);\n    vec2 uv = vec2(c * d.x - s * d.y, s * d.x + c * d.y) / uSize + 0.5;\n    vec2 wob = vec2(fbm(uv * 3.0 + vec2(uTime * 0.35, 0.0)), fbm(uv * 3.0 + vec2(5.2, uTime * 0.3))) - 0.5;\n    uv += wob * (0.10 * uMelt + 0.010);\n    vec4 f = texture(uField, uv);\n    // lumpy, slightly out-of-focus outline: wobble the lookup and soften with a few taps\n    vec2 edgeUv = uv + (vec2(fbm(uv * 9.0 + 1.7), fbm(uv * 9.0 + 8.3)) - 0.5) * 0.010\n            + (vec2(noise(uv * 46.0 + 4.0), noise(uv * 46.0 + 9.0)) - 0.5) * 0.007;\n    float e = 2.4 / 1024.0;\n    float crisp = (texture(uMask, edgeUv).r * 2.0 + texture(uMask, edgeUv + vec2(e, e)).r + texture(uMask, edgeUv + vec2(-e, e)).r\n            + texture(uMask, edgeUv + vec2(e, -e)).r + texture(uMask, edgeUv + vec2(-e, -e)).r) / 6.0;\n    // the melted blob: thresholded heavy blur, its height has a steep rounded edge\n    float blob = smoothstep(0.34, 0.46, f.g);\n    float mask = mix(crisp, blob, uMelt);\n    vec2 t = vec2(1.5 / 256.0, 0.0);\n    vec2 fx = field(uv + t.xy) - field(uv - t.xy);\n    vec2 fy = field(uv + t.yx) - field(uv - t.yx);\n    float bx = smoothstep(0.30, 0.62, field(uv + t.xy).g) - smoothstep(0.30, 0.62, field(uv - t.xy).g);\n    float by = smoothstep(0.30, 0.62, field(uv + t.yx).g) - smoothstep(0.30, 0.62, field(uv - t.yx).g);\n    float hx = mix(fx.r, bx * 0.55, uMelt);\n    float hy = mix(fy.r, by * 0.55, uMelt);\n    float height = mix(f.r, smoothstep(0.30, 0.62, f.g), uMelt);\n    // snow lumps: a height-like noise whose gradient tilts the normal\n    vec2 q = uv * 30.0 + 3.1;\n    float le = 0.035;\n    float l0 = fbm(q);\n    float lx = fbm(q + vec2(le, 0.0)) - l0;\n    float ly = fbm(q + vec2(0.0, le)) - l0;\n    float grain = fbm(uv * 70.0) - 0.5;\n    float fine = noise(uv * 360.0) - 0.5;\n    vec2 bump = vec2(lx, ly) / le * 0.12 + vec2(grain) * 0.10 + vec2(fine) * 0.04;\n    vec3 n = normalize(vec3(-hx * 6.0 - bump.x, -hy * 6.0 - bump.y, 1.0));\n    vec3 L = normalize(vec3(-0.20, -0.80, 0.62));\n    float diff = dot(n, L);\n    float ao = smoothstep(0.0, 0.5, height);\n    float lit = clamp(diff * 1.10 + 0.34, 0.0, 1.0) * mix(0.86, 1.0, ao);\n    vec3 shade = vec3(0.77, 0.85, 0.97);\n    vec3 col = mix(shade, vec3(1.0), smoothstep(0.20, 0.82, lit));\n    // faint blue-grey patches between lumps\n    col = mix(col, vec3(0.90, 0.93, 0.98), smoothstep(0.55, 0.75, fbm(uv * 24.0 + 7.7)) * 0.45);\n    col = mix(col, vec3(1.0), 0.06) + fine * 0.015;\n    // soft blue contact shadow under the ghost\n    float under = texture(uField, uv - vec2(0.004, 0.016)).b;\n    vec4 shadow = vec4(0.82, 0.88, 0.98, 1.0) * under * 0.30 * (1.0 - mask);\n    frag = (vec4(col, 1.0) * mask + shadow) * uAlpha;\n}\n";
   private static final String BG_FS = "#version 330 core\nin vec2 vPos;\nout vec4 frag;\nuniform vec2 uView;\nuniform float uTime;\nfloat hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\nfloat noise(vec2 p) {\n    vec2 i = floor(p); vec2 f = fract(p); vec2 u = f * f * (3.0 - 2.0 * f);\n    return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);\n}\nfloat fbm(vec2 p) {\n    float v = 0.0; float a = 0.5;\n    for (int i = 0; i < 5; i++) { v += a * noise(p); p *= 2.0; a *= 0.5; }\n    return v;\n}\nvoid main() {\n    vec2 uv = vPos / uView;\n    vec3 light = vec3(0.957, 0.973, 0.996);\n    vec3 base = vec3(0.929, 0.953, 0.984);\n    vec3 col = mix(light, base, smoothstep(0.0, 1.0, uv.x * 0.75 + uv.y * 0.25));\n    vec2 q = uv * vec2(uView.x / uView.y, 1.0);\n    float clouds = fbm(q * 2.2 + vec2(uTime * 0.012, uTime * 0.004));\n    float wisps = fbm(q * 5.5 - vec2(uTime * 0.01, 0.0));\n    col += (clouds - 0.5) * 0.035 + (wisps - 0.5) * 0.012;\n    col += (hash(vPos) - 0.5) * 0.006;\n    frag = vec4(col, 1.0);\n}\n";
   private static GLProgram program;
   private static GLProgram background;
   private static int maskTex;
   private static int fieldTex;
   private static boolean failed;

   private GhostRenderer() {
   }

   private static boolean init() {
      if (program != null) {
         return true;
      } else if (failed) {
         return false;
      } else {
         try {
            program = MenuGL.compileExtra(
               "ghost",
               "#version 330 core\nin vec2 vPos;\nout vec4 frag;\nuniform sampler2D uMask;\nuniform sampler2D uField;\nuniform vec2 uCenter;\nuniform float uSize;\nuniform float uAngle;\nuniform float uTime;\nuniform float uMelt;\nuniform float uAlpha;\nfloat hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\nfloat noise(vec2 p) {\n    vec2 i = floor(p); vec2 f = fract(p); vec2 u = f * f * (3.0 - 2.0 * f);\n    return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);\n}\nfloat fbm(vec2 p) {\n    float v = 0.0; float a = 0.5;\n    for (int i = 0; i < 5; i++) { v += a * noise(p); p *= 2.03; a *= 0.5; }\n    return v;\n}\nvec2 field(vec2 uv) { return texture(uField, uv).rg; }\nvoid main() {\n    vec2 d = vPos - uCenter;\n    float c = cos(-uAngle); float s = sin(-uAngle);\n    vec2 uv = vec2(c * d.x - s * d.y, s * d.x + c * d.y) / uSize + 0.5;\n    vec2 wob = vec2(fbm(uv * 3.0 + vec2(uTime * 0.35, 0.0)), fbm(uv * 3.0 + vec2(5.2, uTime * 0.3))) - 0.5;\n    uv += wob * (0.10 * uMelt + 0.010);\n    vec4 f = texture(uField, uv);\n    // lumpy, slightly out-of-focus outline: wobble the lookup and soften with a few taps\n    vec2 edgeUv = uv + (vec2(fbm(uv * 9.0 + 1.7), fbm(uv * 9.0 + 8.3)) - 0.5) * 0.010\n            + (vec2(noise(uv * 46.0 + 4.0), noise(uv * 46.0 + 9.0)) - 0.5) * 0.007;\n    float e = 2.4 / 1024.0;\n    float crisp = (texture(uMask, edgeUv).r * 2.0 + texture(uMask, edgeUv + vec2(e, e)).r + texture(uMask, edgeUv + vec2(-e, e)).r\n            + texture(uMask, edgeUv + vec2(e, -e)).r + texture(uMask, edgeUv + vec2(-e, -e)).r) / 6.0;\n    // the melted blob: thresholded heavy blur, its height has a steep rounded edge\n    float blob = smoothstep(0.34, 0.46, f.g);\n    float mask = mix(crisp, blob, uMelt);\n    vec2 t = vec2(1.5 / 256.0, 0.0);\n    vec2 fx = field(uv + t.xy) - field(uv - t.xy);\n    vec2 fy = field(uv + t.yx) - field(uv - t.yx);\n    float bx = smoothstep(0.30, 0.62, field(uv + t.xy).g) - smoothstep(0.30, 0.62, field(uv - t.xy).g);\n    float by = smoothstep(0.30, 0.62, field(uv + t.yx).g) - smoothstep(0.30, 0.62, field(uv - t.yx).g);\n    float hx = mix(fx.r, bx * 0.55, uMelt);\n    float hy = mix(fy.r, by * 0.55, uMelt);\n    float height = mix(f.r, smoothstep(0.30, 0.62, f.g), uMelt);\n    // snow lumps: a height-like noise whose gradient tilts the normal\n    vec2 q = uv * 30.0 + 3.1;\n    float le = 0.035;\n    float l0 = fbm(q);\n    float lx = fbm(q + vec2(le, 0.0)) - l0;\n    float ly = fbm(q + vec2(0.0, le)) - l0;\n    float grain = fbm(uv * 70.0) - 0.5;\n    float fine = noise(uv * 360.0) - 0.5;\n    vec2 bump = vec2(lx, ly) / le * 0.12 + vec2(grain) * 0.10 + vec2(fine) * 0.04;\n    vec3 n = normalize(vec3(-hx * 6.0 - bump.x, -hy * 6.0 - bump.y, 1.0));\n    vec3 L = normalize(vec3(-0.20, -0.80, 0.62));\n    float diff = dot(n, L);\n    float ao = smoothstep(0.0, 0.5, height);\n    float lit = clamp(diff * 1.10 + 0.34, 0.0, 1.0) * mix(0.86, 1.0, ao);\n    vec3 shade = vec3(0.77, 0.85, 0.97);\n    vec3 col = mix(shade, vec3(1.0), smoothstep(0.20, 0.82, lit));\n    // faint blue-grey patches between lumps\n    col = mix(col, vec3(0.90, 0.93, 0.98), smoothstep(0.55, 0.75, fbm(uv * 24.0 + 7.7)) * 0.45);\n    col = mix(col, vec3(1.0), 0.06) + fine * 0.015;\n    // soft blue contact shadow under the ghost\n    float under = texture(uField, uv - vec2(0.004, 0.016)).b;\n    vec4 shadow = vec4(0.82, 0.88, 0.98, 1.0) * under * 0.30 * (1.0 - mask);\n    frag = (vec4(col, 1.0) * mask + shadow) * uAlpha;\n}\n"
            );
            background = MenuGL.compileExtra(
               "menu_bg",
               "#version 330 core\nin vec2 vPos;\nout vec4 frag;\nuniform vec2 uView;\nuniform float uTime;\nfloat hash(vec2 p) { return fract(sin(dot(p, vec2(127.1, 311.7))) * 43758.5453); }\nfloat noise(vec2 p) {\n    vec2 i = floor(p); vec2 f = fract(p); vec2 u = f * f * (3.0 - 2.0 * f);\n    return mix(mix(hash(i), hash(i + vec2(1, 0)), u.x), mix(hash(i + vec2(0, 1)), hash(i + vec2(1, 1)), u.x), u.y);\n}\nfloat fbm(vec2 p) {\n    float v = 0.0; float a = 0.5;\n    for (int i = 0; i < 5; i++) { v += a * noise(p); p *= 2.0; a *= 0.5; }\n    return v;\n}\nvoid main() {\n    vec2 uv = vPos / uView;\n    vec3 light = vec3(0.957, 0.973, 0.996);\n    vec3 base = vec3(0.929, 0.953, 0.984);\n    vec3 col = mix(light, base, smoothstep(0.0, 1.0, uv.x * 0.75 + uv.y * 0.25));\n    vec2 q = uv * vec2(uView.x / uView.y, 1.0);\n    float clouds = fbm(q * 2.2 + vec2(uTime * 0.012, uTime * 0.004));\n    float wisps = fbm(q * 5.5 - vec2(uTime * 0.01, 0.0));\n    col += (clouds - 0.5) * 0.035 + (wisps - 0.5) * 0.012;\n    col += (hash(vPos) - 0.5) * 0.006;\n    frag = vec4(col, 1.0);\n}\n"
            );
            buildTextures();
            return true;
         } catch (RuntimeException var1) {
            failed = true;
            LoggerFactory.getLogger("AppleMenu").error("Ghost shader failed", var1);
            return false;
         }
      }
   }

   private static void buildTextures() {
      double margin = 128.0;
      byte[] mask = rasterize(1024, margin, 768.0, true);
      ByteBuffer mb = MemoryUtil.memAlloc(1048576);
      mb.put(mask).flip();
      maskTex = MenuGL.uploadR8(mb, 1024, 1024, true);
      MemoryUtil.memFree(mb);
      float[] small = downsample(mask, 1024, 256);
      float[] faceless = downsample(rasterize(1024, margin, 768.0, false), 1024, 256);
      float[] relief = blur(small, 256, 5, 3);
      float[] blob = blur(faceless, 256, 16, 3);
      float[] shadow = blur(faceless, 256, 7, 3);
      ByteBuffer fb = MemoryUtil.memAlloc(262144);

      for (int i = 0; i < 65536; i++) {
         fb.put(b(relief[i])).put(b(blob[i])).put(b(shadow[i])).put((byte)-1);
      }

      fb.flip();
      fieldTex = MenuGL.uploadRGBA(fb, 256, 256, true);
      MemoryUtil.memFree(fb);
   }

   private static byte b(float v) {
      return (byte)Math.round(Math.max(0.0F, Math.min(1.0F, v)) * 255.0F);
   }

   static byte[] rasterize(int size, double offset, double ghostSize, boolean face) {
      BufferedImage img = new BufferedImage(size, size, 10);
      Graphics2D g = img.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setColor(Color.WHITE);
      g.fill(GhostShape.area(offset, offset, ghostSize, face));
      g.dispose();
      return ((DataBufferByte)img.getRaster().getDataBuffer()).getData();
   }

   private static float[] downsample(byte[] src, int from, int to) {
      int k = from / to;
      float[] out = new float[to * to];

      for (int y = 0; y < to; y++) {
         for (int x = 0; x < to; x++) {
            int sum = 0;

            for (int yy = 0; yy < k; yy++) {
               int row = (y * k + yy) * from + x * k;

               for (int xx = 0; xx < k; xx++) {
                  sum += src[row + xx] & 255;
               }
            }

            out[y * to + x] = sum / (255.0F * k * k);
         }
      }

      return out;
   }

   private static float[] blur(float[] src, int n, int radius, int passes) {
      float[] a = (float[])src.clone();
      float[] tmp = new float[a.length];

      for (int p = 0; p < passes; p++) {
         for (int y = 0; y < n; y++) {
            float acc = 0.0F;

            for (int x = -radius; x <= radius; x++) {
               acc += a[y * n + Math.max(0, Math.min(n - 1, x))];
            }

            for (int x = 0; x < n; x++) {
               tmp[y * n + x] = acc / (radius * 2 + 1);
               acc += a[y * n + Math.min(n - 1, x + radius + 1)] - a[y * n + Math.max(0, x - radius)];
            }
         }

         for (int x = 0; x < n; x++) {
            float acc = 0.0F;

            for (int y = -radius; y <= radius; y++) {
               acc += tmp[Math.max(0, Math.min(n - 1, y)) * n + x];
            }

            for (int y = 0; y < n; y++) {
               a[y * n + x] = acc / (radius * 2 + 1);
               acc += tmp[Math.min(n - 1, y + radius + 1) * n + x] - tmp[Math.max(0, y - radius) * n + x];
            }
         }
      }

      return a;
   }

   public static void drawBackground(float time) {
      if (!MenuGL.ready()) return;
      float width = MenuGL.viewWidth() / MenuGL.scale;
      float height = MenuGL.viewHeight() / MenuGL.scale;
      float cropHeight = Math.min(1.0F, height / width * (1672.0F / 941.0F));
      float v0 = (1.0F - cropHeight) * 0.5F;
      MenuGL.textureRegionRotated(WinterBackgroundTexture.get(),
            (MenuGL.viewWidth() * 0.5F - MenuGL.offsetX) / MenuGL.scale,
            (MenuGL.viewHeight() * 0.5F - MenuGL.offsetY) / MenuGL.scale,
            width, height, 0.0F, 1.0F, -1, 0.0F, v0, 1.0F, v0 + cropHeight);
   }

   public static void draw(float cx, float cy, float size, float angle, float time, float melt, float alpha) {
      if (MenuGL.ready() && init()) {
         float texSize = MenuGL.px(size / 0.75F);
         float pcx = MenuGL.sx(cx);
         float pcy = MenuGL.sy(cy);
         GL20.glUseProgram(program.id);
         MenuGL.applyCommon(program);
         program.set1("uAlpha", alpha * MenuGL.alpha());
         GL13.glActiveTexture(33985);
         GL11.glBindTexture(3553, fieldTex);
         GL13.glActiveTexture(33984);
         GL11.glBindTexture(3553, maskTex);
         program.set1i("uMask", 0);
         program.set1i("uField", 1);
         program.set2("uCenter", pcx, pcy);
         program.set1("uSize", texSize);
         program.set1("uAngle", angle);
         program.set1("uTime", time);
         program.set1("uMelt", melt);
         float half = texSize * 0.75F;
         MenuGL.quad(pcx - half, pcy - half, pcx + half, pcy + half, 0.0F, 0.0F, 1.0F, 1.0F);
         GL13.glActiveTexture(33985);
         GL11.glBindTexture(3553, 0);
         GL13.glActiveTexture(33984);
      }
   }
}
