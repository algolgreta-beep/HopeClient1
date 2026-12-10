package dev.wtfpolar.menu.gfx;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL33;
import org.lwjgl.system.MemoryStack;
import org.slf4j.LoggerFactory;

public final class MenuGL {
   static final String VERTEX = "#version 330 core\nlayout(location = 0) in vec2 aPos;\nlayout(location = 1) in vec2 aUv;\nuniform vec2 uView;\nout vec2 vPos;\nout vec2 vUv;\nvoid main() {\n    vPos = aPos;\n    vUv = aUv;\n    gl_Position = vec4(aPos.x / uView.x * 2.0 - 1.0, 1.0 - aPos.y / uView.y * 2.0, 0.0, 1.0);\n}\n";
   static final String CLIP = "uniform vec4 uClip;\nuniform vec2 uFade;\nuniform float uAlpha;\nfloat clipFactor(vec2 p) {\n    if (p.x < uClip.x || p.y < uClip.y || p.x > uClip.z || p.y > uClip.w) return 0.0;\n    float f = 1.0;\n    if (uFade.x > 0.0) f *= clamp((p.y - uClip.y) / uFade.x, 0.0, 1.0);\n    if (uFade.y > 0.0) f *= clamp((uClip.w - p.y) / uFade.y, 0.0, 1.0);\n    return f * uAlpha;\n}\nfloat sdRound(vec2 p, vec2 b, float r) {\n    vec2 q = abs(p) - b + r;\n    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n}\n";
   private static final String SHAPE_FS = "#version 330 core\nin vec2 vPos;\nout vec4 frag;\nuniform vec4 uRect;\nuniform float uRadius;\nuniform vec4 uFill;\nuniform vec4 uBorder;\nuniform float uBorderW;\nuniform vec4 uShadow;\nuniform vec4 uShadowGeo;\nuniform vec3 uSpot;\nuniform vec4 uSpotColor;\nuniform vec4 uClip;\nuniform vec2 uFade;\nuniform float uAlpha;\nfloat clipFactor(vec2 p) {\n    if (p.x < uClip.x || p.y < uClip.y || p.x > uClip.z || p.y > uClip.w) return 0.0;\n    float f = 1.0;\n    if (uFade.x > 0.0) f *= clamp((p.y - uClip.y) / uFade.x, 0.0, 1.0);\n    if (uFade.y > 0.0) f *= clamp((uClip.w - p.y) / uFade.y, 0.0, 1.0);\n    return f * uAlpha;\n}\nfloat sdRound(vec2 p, vec2 b, float r) {\n    vec2 q = abs(p) - b + r;\n    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n}\nfloat gauss(float d, float sigma) {\n    // 1 - cdf of a gaussian falloff around the edge, cheap erf approximation\n    float x = d / max(sigma, 0.001) * 0.7071;\n    float s = sign(x); x = abs(x);\n    float t = 1.0 / (1.0 + 0.3275911 * x);\n    float y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x);\n    return 0.5 - 0.5 * s * y;\n}\nvoid main() {\n    vec2 c = uRect.xy + uRect.zw * 0.5;\n    vec2 hb = uRect.zw * 0.5;\n    float r = min(uRadius, min(hb.x, hb.y));\n    float d = sdRound(vPos - c, hb, r);\n    vec4 col = vec4(0.0);\n    if (uShadow.a > 0.0) {\n        float spread = uShadowGeo.w;\n        float ds = sdRound(vPos - c - uShadowGeo.xy, hb + spread, r + spread);\n        float s = gauss(ds, uShadowGeo.z * 0.5);\n        col = vec4(uShadow.rgb, 1.0) * uShadow.a * s * (1.0 - clamp(0.5 - d, 0.0, 1.0));\n    }\n    float cov = clamp(0.5 - d, 0.0, 1.0);\n    vec4 fill = vec4(uFill.rgb * uFill.a, uFill.a);\n    if (uSpotColor.a > 0.0 && uSpot.z > 0.0) {\n        float sd = length(vPos - uSpot.xy) - uSpot.z;\n        float sa = clamp(0.5 - sd, 0.0, 1.0) * uSpotColor.a;\n        fill = vec4(uSpotColor.rgb, 1.0) * sa + fill * (1.0 - sa);\n    }\n    if (uBorderW > 0.0 && uBorder.a > 0.0) {\n        float inner = clamp(0.5 - (d + uBorderW), 0.0, 1.0);\n        float ba = clamp(cov - inner, 0.0, 1.0) / max(cov, 0.0001) * uBorder.a;\n        fill = vec4(uBorder.rgb, 1.0) * ba + fill * (1.0 - ba);\n    }\n    col = fill * cov + col;\n    frag = col * clipFactor(vPos);\n}\n";
   private static final String TEX_FS = "#version 330 core\nin vec2 vPos;\nin vec2 vUv;\nout vec4 frag;\nuniform sampler2D uTex;\nuniform vec4 uColor;\nuniform int uMode;\nuniform vec4 uMaskRect;\nuniform float uMaskRadius;\nuniform vec4 uClip;\nuniform vec2 uFade;\nuniform float uAlpha;\nfloat clipFactor(vec2 p) {\n    if (p.x < uClip.x || p.y < uClip.y || p.x > uClip.z || p.y > uClip.w) return 0.0;\n    float f = 1.0;\n    if (uFade.x > 0.0) f *= clamp((p.y - uClip.y) / uFade.x, 0.0, 1.0);\n    if (uFade.y > 0.0) f *= clamp((uClip.w - p.y) / uFade.y, 0.0, 1.0);\n    return f * uAlpha;\n}\nfloat sdRound(vec2 p, vec2 b, float r) {\n    vec2 q = abs(p) - b + r;\n    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n}\nvoid main() {\n    vec4 t = texture(uTex, vUv);\n    vec4 c;\n    if (uMode == 1) {\n        c = vec4(uColor.rgb, 1.0) * uColor.a * t.r;\n    } else if (uMode == 2) {\n        c = vec4(t.rgb * uColor.rgb, t.a) * uColor.a;\n    } else {\n        c = vec4(t.rgb * uColor.rgb * t.a, t.a) * uColor.a;\n    }\n    if (uMaskRadius >= 0.0) {\n        vec2 hb = uMaskRect.zw * 0.5;\n        float d = sdRound(vPos - uMaskRect.xy - hb, hb, min(uMaskRadius, min(hb.x, hb.y)));\n        c *= clamp(0.5 - d, 0.0, 1.0);\n    }\n    frag = c * clipFactor(vPos);\n}\n";
   private static final String BLUR_FS = "#version 330 core\nin vec2 vPos;\nin vec2 vUv;\nout vec4 frag;\nuniform sampler2D uTex;\nuniform vec2 uDir;\nuniform float uSigma;\nuniform float uOpacity;\nvoid main() {\n    if (uSigma < 0.05) { frag = texture(uTex, vUv) * uOpacity; return; }\n    vec2 texel = 1.0 / vec2(textureSize(uTex, 0));\n    float stride = max(1.0, uSigma / 6.0);\n    int taps = int(min(ceil(uSigma * 3.0 / stride), 24.0));\n    vec4 sum = vec4(0.0);\n    float wsum = 0.0;\n    for (int i = -24; i <= 24; i++) {\n        if (abs(i) > taps) continue;\n        float off = float(i) * stride;\n        float w = exp(-off * off / (2.0 * uSigma * uSigma));\n        sum += texture(uTex, vUv + uDir * texel * off) * w;\n        wsum += w;\n    }\n    frag = sum / wsum * uOpacity;\n}\n";
   public static float scale = 1.0F;
   public static boolean toScreen;
   public static float offsetX;
   public static float offsetY;
   static int viewW;
   static int viewH;
   private static GLProgram shapeProgram;
   private static GLProgram texProgram;
   private static GLProgram blurProgram;
   private static int vao;
   private static int vbo;
   private static boolean broken;
   private static final float[] clip = new float[]{-1.0E9F, -1.0E9F, 1.0E9F, 1.0E9F};
   private static final float[] fade = new float[]{0.0F, 0.0F};
   private static float globalAlpha = 1.0F;
   private static MenuGL.Layer layer;
   private static MenuGL.Layer temp;
   private static final int[] savedInts = new int[24];
   private static final boolean[] savedFlags = new boolean[6];
   private static final int[] savedViewport = new int[4];
   private static final int[] savedScissor = new int[4];
   private static final boolean[] savedColorMask = new boolean[4];
   private static final MenuGL.Shape SHAPE = new MenuGL.Shape();

   private MenuGL() {
   }

   public static boolean ready() {
      return !broken;
   }

   private static void init() {
      if (shapeProgram == null && !broken) {
         try {
            shapeProgram = new GLProgram(
               "shape",
               "#version 330 core\nlayout(location = 0) in vec2 aPos;\nlayout(location = 1) in vec2 aUv;\nuniform vec2 uView;\nout vec2 vPos;\nout vec2 vUv;\nvoid main() {\n    vPos = aPos;\n    vUv = aUv;\n    gl_Position = vec4(aPos.x / uView.x * 2.0 - 1.0, 1.0 - aPos.y / uView.y * 2.0, 0.0, 1.0);\n}\n",
               "#version 330 core\nin vec2 vPos;\nout vec4 frag;\nuniform vec4 uRect;\nuniform float uRadius;\nuniform vec4 uFill;\nuniform vec4 uBorder;\nuniform float uBorderW;\nuniform vec4 uShadow;\nuniform vec4 uShadowGeo;\nuniform vec3 uSpot;\nuniform vec4 uSpotColor;\nuniform vec4 uClip;\nuniform vec2 uFade;\nuniform float uAlpha;\nfloat clipFactor(vec2 p) {\n    if (p.x < uClip.x || p.y < uClip.y || p.x > uClip.z || p.y > uClip.w) return 0.0;\n    float f = 1.0;\n    if (uFade.x > 0.0) f *= clamp((p.y - uClip.y) / uFade.x, 0.0, 1.0);\n    if (uFade.y > 0.0) f *= clamp((uClip.w - p.y) / uFade.y, 0.0, 1.0);\n    return f * uAlpha;\n}\nfloat sdRound(vec2 p, vec2 b, float r) {\n    vec2 q = abs(p) - b + r;\n    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n}\nfloat gauss(float d, float sigma) {\n    // 1 - cdf of a gaussian falloff around the edge, cheap erf approximation\n    float x = d / max(sigma, 0.001) * 0.7071;\n    float s = sign(x); x = abs(x);\n    float t = 1.0 / (1.0 + 0.3275911 * x);\n    float y = 1.0 - (((((1.061405429 * t - 1.453152027) * t) + 1.421413741) * t - 0.284496736) * t + 0.254829592) * t * exp(-x * x);\n    return 0.5 - 0.5 * s * y;\n}\nvoid main() {\n    vec2 c = uRect.xy + uRect.zw * 0.5;\n    vec2 hb = uRect.zw * 0.5;\n    float r = min(uRadius, min(hb.x, hb.y));\n    float d = sdRound(vPos - c, hb, r);\n    vec4 col = vec4(0.0);\n    if (uShadow.a > 0.0) {\n        float spread = uShadowGeo.w;\n        float ds = sdRound(vPos - c - uShadowGeo.xy, hb + spread, r + spread);\n        float s = gauss(ds, uShadowGeo.z * 0.5);\n        col = vec4(uShadow.rgb, 1.0) * uShadow.a * s * (1.0 - clamp(0.5 - d, 0.0, 1.0));\n    }\n    float cov = clamp(0.5 - d, 0.0, 1.0);\n    vec4 fill = vec4(uFill.rgb * uFill.a, uFill.a);\n    if (uSpotColor.a > 0.0 && uSpot.z > 0.0) {\n        float sd = length(vPos - uSpot.xy) - uSpot.z;\n        float sa = clamp(0.5 - sd, 0.0, 1.0) * uSpotColor.a;\n        fill = vec4(uSpotColor.rgb, 1.0) * sa + fill * (1.0 - sa);\n    }\n    if (uBorderW > 0.0 && uBorder.a > 0.0) {\n        float inner = clamp(0.5 - (d + uBorderW), 0.0, 1.0);\n        float ba = clamp(cov - inner, 0.0, 1.0) / max(cov, 0.0001) * uBorder.a;\n        fill = vec4(uBorder.rgb, 1.0) * ba + fill * (1.0 - ba);\n    }\n    col = fill * cov + col;\n    frag = col * clipFactor(vPos);\n}\n"
            );
            texProgram = new GLProgram(
               "tex",
               "#version 330 core\nlayout(location = 0) in vec2 aPos;\nlayout(location = 1) in vec2 aUv;\nuniform vec2 uView;\nout vec2 vPos;\nout vec2 vUv;\nvoid main() {\n    vPos = aPos;\n    vUv = aUv;\n    gl_Position = vec4(aPos.x / uView.x * 2.0 - 1.0, 1.0 - aPos.y / uView.y * 2.0, 0.0, 1.0);\n}\n",
               "#version 330 core\nin vec2 vPos;\nin vec2 vUv;\nout vec4 frag;\nuniform sampler2D uTex;\nuniform vec4 uColor;\nuniform int uMode;\nuniform vec4 uMaskRect;\nuniform float uMaskRadius;\nuniform vec4 uClip;\nuniform vec2 uFade;\nuniform float uAlpha;\nfloat clipFactor(vec2 p) {\n    if (p.x < uClip.x || p.y < uClip.y || p.x > uClip.z || p.y > uClip.w) return 0.0;\n    float f = 1.0;\n    if (uFade.x > 0.0) f *= clamp((p.y - uClip.y) / uFade.x, 0.0, 1.0);\n    if (uFade.y > 0.0) f *= clamp((uClip.w - p.y) / uFade.y, 0.0, 1.0);\n    return f * uAlpha;\n}\nfloat sdRound(vec2 p, vec2 b, float r) {\n    vec2 q = abs(p) - b + r;\n    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;\n}\nvoid main() {\n    vec4 t = texture(uTex, vUv);\n    vec4 c;\n    if (uMode == 1) {\n        c = vec4(uColor.rgb, 1.0) * uColor.a * t.r;\n    } else if (uMode == 2) {\n        c = vec4(t.rgb * uColor.rgb, t.a) * uColor.a;\n    } else {\n        c = vec4(t.rgb * uColor.rgb * t.a, t.a) * uColor.a;\n    }\n    if (uMaskRadius >= 0.0) {\n        vec2 hb = uMaskRect.zw * 0.5;\n        float d = sdRound(vPos - uMaskRect.xy - hb, hb, min(uMaskRadius, min(hb.x, hb.y)));\n        c *= clamp(0.5 - d, 0.0, 1.0);\n    }\n    frag = c * clipFactor(vPos);\n}\n"
            );
            blurProgram = new GLProgram(
               "blur",
               "#version 330 core\nlayout(location = 0) in vec2 aPos;\nlayout(location = 1) in vec2 aUv;\nuniform vec2 uView;\nout vec2 vPos;\nout vec2 vUv;\nvoid main() {\n    vPos = aPos;\n    vUv = aUv;\n    gl_Position = vec4(aPos.x / uView.x * 2.0 - 1.0, 1.0 - aPos.y / uView.y * 2.0, 0.0, 1.0);\n}\n",
               "#version 330 core\nin vec2 vPos;\nin vec2 vUv;\nout vec4 frag;\nuniform sampler2D uTex;\nuniform vec2 uDir;\nuniform float uSigma;\nuniform float uOpacity;\nvoid main() {\n    if (uSigma < 0.05) { frag = texture(uTex, vUv) * uOpacity; return; }\n    vec2 texel = 1.0 / vec2(textureSize(uTex, 0));\n    float stride = max(1.0, uSigma / 6.0);\n    int taps = int(min(ceil(uSigma * 3.0 / stride), 24.0));\n    vec4 sum = vec4(0.0);\n    float wsum = 0.0;\n    for (int i = -24; i <= 24; i++) {\n        if (abs(i) > taps) continue;\n        float off = float(i) * stride;\n        float w = exp(-off * off / (2.0 * uSigma * uSigma));\n        sum += texture(uTex, vUv + uDir * texel * off) * w;\n        wsum += w;\n    }\n    frag = sum / wsum * uOpacity;\n}\n"
            );
            vao = GL30.glGenVertexArrays();
            vbo = GL15.glGenBuffers();
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(34962, vbo);
            GL15.glBufferData(34962, 64L, 35048);
            GL20.glEnableVertexAttribArray(0);
            GL20.glVertexAttribPointer(0, 2, 5126, false, 16, 0L);
            GL20.glEnableVertexAttribArray(1);
            GL20.glVertexAttribPointer(1, 2, 5126, false, 16, 8L);
         } catch (RuntimeException var1) {
            broken = true;
            LoggerFactory.getLogger("AppleMenu").error("Menu renderer init failed", var1);
         }
      }
   }

   static GLProgram compileExtra(String name, String fragment) {
      return new GLProgram(
         name,
         "#version 330 core\nlayout(location = 0) in vec2 aPos;\nlayout(location = 1) in vec2 aUv;\nuniform vec2 uView;\nout vec2 vPos;\nout vec2 vUv;\nvoid main() {\n    vPos = aPos;\n    vUv = aUv;\n    gl_Position = vec4(aPos.x / uView.x * 2.0 - 1.0, 1.0 - aPos.y / uView.y * 2.0, 0.0, 1.0);\n}\n",
         fragment
      );
   }

   public static boolean begin() {
      saveState();
      init();
      if (broken) {
         restoreState();
         return false;
      } else {
         viewW = LegacyGL.mainWidth();
         viewH = LegacyGL.mainHeight();
         GL30.glBindFramebuffer(36160, toScreen ? 0 : LegacyGL.mainFramebufferId());
         GL11.glViewport(0, 0, viewW, viewH);
         GL11.glEnable(3042);
         GL14.glBlendFuncSeparate(1, 771, 1, 771);
         GL14.glBlendEquation(32774);
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         GL11.glDisable(2884);
         GL11.glDisable(3089);
         GL11.glDisable(2960);
         GL11.glColorMask(true, true, true, true);
         GL13.glActiveTexture(33984);
         GL33.glBindSampler(0, 0);
         GL30.glBindVertexArray(vao);
         GL15.glBindBuffer(34962, vbo);
         resetClip();
         globalAlpha = 1.0F;
         return true;
      }
   }

   public static boolean beginTo(int framebuffer, int w, int h) {
      saveState();
      init();
      if (broken) {
         restoreState();
         return false;
      } else {
         viewW = w;
         viewH = h;
         GL30.glBindFramebuffer(36160, framebuffer);
         GL11.glViewport(0, 0, viewW, viewH);
         GL11.glEnable(3042);
         GL14.glBlendFuncSeparate(1, 771, 1, 771);
         GL14.glBlendEquation(32774);
         GL11.glDisable(2929);
         GL11.glDepthMask(false);
         GL11.glDisable(2884);
         GL11.glDisable(3089);
         GL11.glDisable(2960);
         GL11.glColorMask(true, true, true, true);
         GL13.glActiveTexture(33984);
         GL33.glBindSampler(0, 0);
         GL30.glBindVertexArray(vao);
         GL15.glBindBuffer(34962, vbo);
         resetClip();
         globalAlpha = 1.0F;
         return true;
      }
   }

   public static void end() {
      restoreState();
   }

   public static int viewWidth() {
      return viewW;
   }

   public static int viewHeight() {
      return viewH;
   }

   private static void saveState() {
      savedInts[0] = GL11.glGetInteger(35725);
      savedInts[1] = GL11.glGetInteger(34229);
      savedInts[2] = GL11.glGetInteger(34964);
      savedInts[3] = GL11.glGetInteger(34016);
      GL13.glActiveTexture(33984);
      savedInts[4] = GL11.glGetInteger(32873);
      savedInts[5] = GL11.glGetInteger(35097);
      savedInts[6] = GL11.glGetInteger(32969);
      savedInts[7] = GL11.glGetInteger(32968);
      savedInts[8] = GL11.glGetInteger(32971);
      savedInts[9] = GL11.glGetInteger(32970);
      savedInts[10] = GL11.glGetInteger(32777);
      savedInts[11] = GL11.glGetInteger(34877);
      savedInts[12] = GL11.glGetInteger(36006);
      savedInts[13] = GL11.glGetInteger(36010);
      savedInts[14] = GL11.glGetInteger(3317);
      savedInts[15] = GL11.glGetInteger(3314);
      savedInts[16] = GL11.glGetInteger(3316);
      savedInts[17] = GL11.glGetInteger(3315);
      savedInts[18] = GL11.glGetInteger(2930);
      GL13.glActiveTexture(33985);
      savedInts[19] = GL11.glGetInteger(32873);
      savedInts[20] = GL11.glGetInteger(35097);
      GL33.glBindSampler(1, 0);
      GL13.glActiveTexture(33984);
      savedFlags[0] = GL11.glIsEnabled(3042);
      savedFlags[1] = GL11.glIsEnabled(2929);
      savedFlags[2] = GL11.glIsEnabled(2884);
      savedFlags[3] = GL11.glIsEnabled(3089);
      savedFlags[4] = GL11.glIsEnabled(2960);
      MemoryStack stack = MemoryStack.stackPush();

      try {
         IntBuffer buf = stack.mallocInt(4);
         GL11.glGetIntegerv(2978, buf);

         for (int i = 0; i < 4; i++) {
            savedViewport[i] = buf.get(i);
         }

         GL11.glGetIntegerv(3088, buf);

         for (int i = 0; i < 4; i++) {
            savedScissor[i] = buf.get(i);
         }

         ByteBuffer mask = stack.malloc(4);
         GL11.glGetBooleanv(3107, mask);

         for (int i = 0; i < 4; i++) {
            savedColorMask[i] = mask.get(i) != 0;
         }
      } catch (Throwable var5) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var4) {
               var5.addSuppressed(var4);
            }
         }

         throw var5;
      }

      if (stack != null) {
         stack.close();
      }

      GL11.glPixelStorei(3317, 1);
      GL11.glPixelStorei(3314, 0);
      GL11.glPixelStorei(3316, 0);
      GL11.glPixelStorei(3315, 0);
   }

   private static void restoreState() {
      GL20.glUseProgram(savedInts[0]);
      GL30.glBindVertexArray(savedInts[1]);
      GL15.glBindBuffer(34962, savedInts[2]);
      GL13.glActiveTexture(33985);
      GL11.glBindTexture(3553, savedInts[19]);
      GL33.glBindSampler(1, savedInts[20]);
      GL13.glActiveTexture(33984);
      GL11.glBindTexture(3553, savedInts[4]);
      GL33.glBindSampler(0, savedInts[5]);
      GL13.glActiveTexture(savedInts[3]);
      GL14.glBlendFuncSeparate(savedInts[6], savedInts[7], savedInts[8], savedInts[9]);
      GL20.glBlendEquationSeparate(savedInts[10], savedInts[11]);
      GL30.glBindFramebuffer(36008, savedInts[13]);
      GL30.glBindFramebuffer(36009, savedInts[12]);
      GL11.glPixelStorei(3317, savedInts[14]);
      GL11.glPixelStorei(3314, savedInts[15]);
      GL11.glPixelStorei(3316, savedInts[16]);
      GL11.glPixelStorei(3315, savedInts[17]);
      GL11.glDepthMask(savedInts[18] != 0);
      toggle(3042, savedFlags[0]);
      toggle(2929, savedFlags[1]);
      toggle(2884, savedFlags[2]);
      toggle(3089, savedFlags[3]);
      toggle(2960, savedFlags[4]);
      GL11.glViewport(savedViewport[0], savedViewport[1], savedViewport[2], savedViewport[3]);
      GL11.glScissor(savedScissor[0], savedScissor[1], savedScissor[2], savedScissor[3]);
      GL11.glColorMask(savedColorMask[0], savedColorMask[1], savedColorMask[2], savedColorMask[3]);
   }

   private static void toggle(int cap, boolean on) {
      if (on) {
         GL11.glEnable(cap);
      } else {
         GL11.glDisable(cap);
      }
   }

   public static float px(float design) {
      return design * scale;
   }

   public static float sx(float designX) {
      return offsetX + designX * scale;
   }

   public static float sy(float designY) {
      return offsetY + designY * scale;
   }

   public static float dx(float pxX) {
      return (pxX - offsetX) / scale;
   }

   public static float dy(float pxY) {
      return (pxY - offsetY) / scale;
   }

   public static void setAlpha(float alpha) {
      globalAlpha = alpha;
   }

   public static float alpha() {
      return globalAlpha;
   }

   public static void setClip(float x, float y, float w, float h, float fadeTop, float fadeBottom) {
      clip[0] = sx(x);
      clip[1] = sy(y);
      clip[2] = sx(x + w);
      clip[3] = sy(y + h);
      fade[0] = px(fadeTop);
      fade[1] = px(fadeBottom);
   }

   public static void resetClip() {
      clip[0] = -1.0E9F;
      clip[1] = -1.0E9F;
      clip[2] = 1.0E9F;
      clip[3] = 1.0E9F;
      fade[0] = 0.0F;
      fade[1] = 0.0F;
   }

   static void applyCommon(GLProgram program) {
      GL20.glUseProgram(program.id);
      program.set2("uView", viewW, viewH);
      program.set4("uClip", clip[0], clip[1], clip[2], clip[3]);
      program.set2("uFade", fade[0], fade[1]);
      program.set1("uAlpha", globalAlpha);
   }

   static void quad(float x0, float y0, float x1, float y1, float u0, float v0, float u1, float v1) {
      MemoryStack stack = MemoryStack.stackPush();

      try {
         FloatBuffer buf = stack.mallocFloat(16);
         buf.put(x0).put(y0).put(u0).put(v0);
         buf.put(x1).put(y0).put(u1).put(v0);
         buf.put(x0).put(y1).put(u0).put(v1);
         buf.put(x1).put(y1).put(u1).put(v1);
         buf.flip();
         GL30.glBindVertexArray(vao);
         GL15.glBindBuffer(34962, vbo);
         GL15.glBufferSubData(34962, 0L, buf);
      } catch (Throwable var12) {
         if (stack != null) {
            try {
               stack.close();
            } catch (Throwable var11) {
               var12.addSuppressed(var11);
            }
         }

         throw var12;
      }

      if (stack != null) {
         stack.close();
      }

      GL11.glDrawArrays(5, 0, 4);
   }

   public static MenuGL.Shape rect(float x, float y, float w, float h, float radius) {
      return SHAPE.reset(x, y, w, h, radius);
   }

   public static void texture(int glTex, float x, float y, float w, float h, int color, int mode, float maskRadius, boolean snap) {
      if (!broken && glTex != 0) {
         GLProgram p = texProgram;
         applyCommon(p);
         float x0 = sx(x);
         float y0 = sy(y);
         float x1 = sx(x + w);
         float y1 = sy(y + h);
         if (snap) {
            float pw = x1 - x0;
            float ph = y1 - y0;
            x0 = Math.round(x0);
            y0 = Math.round(y0);
            x1 = x0 + Math.round(pw);
            y1 = y0 + Math.round(ph);
         }

         GL11.glBindTexture(3553, glTex);
         p.set1i("uTex", 0);
         p.color("uColor", color, 1.0F);
         p.set1i("uMode", mode);
         p.set4("uMaskRect", x0, y0, x1 - x0, y1 - y0);
         p.set1("uMaskRadius", maskRadius < 0.0F ? -1.0F : px(maskRadius));
         quad(x0, y0, x1, y1, 0.0F, 0.0F, 1.0F, 1.0F);
      }
   }

   public static void textureRotated(int glTex, float cx, float cy, float size, float angle, float alpha, int tint) {
      if (!broken && glTex != 0) {
         GLProgram p = texProgram;
         applyCommon(p);
         GL11.glBindTexture(3553, glTex);
         p.set1i("uTex", 0);
         p.set4("uColor", (tint >> 16 & 0xFF) / 255.0F, (tint >> 8 & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, alpha);
         p.set1i("uMode", 2);
         p.set1("uMaskRadius", -1.0F);
         float pcx = sx(cx);
         float pcy = sy(cy);
         float h = px(size) / 2.0F;
         float c = (float)Math.cos(angle);
         float s = (float)Math.sin(angle);
         float[][] corners = new float[][]{{-h, -h, 0.0F, 0.0F}, {h, -h, 1.0F, 0.0F}, {-h, h, 0.0F, 1.0F}, {h, h, 1.0F, 1.0F}};
         MemoryStack stack = MemoryStack.stackPush();

         try {
            FloatBuffer buf = stack.mallocFloat(16);

            for (float[] k : corners) {
               buf.put(pcx + k[0] * c - k[1] * s).put(pcy + k[0] * s + k[1] * c).put(k[2]).put(k[3]);
            }

            buf.flip();
            GL30.glBindVertexArray(vao);
            GL15.glBindBuffer(34962, vbo);
            GL15.glBufferSubData(34962, 0L, buf);
         } catch (Throwable var21) {
            if (stack != null) {
               try {
                  stack.close();
               } catch (Throwable var20) {
                  var21.addSuppressed(var20);
               }
            }

            throw var21;
         }

         if (stack != null) {
            stack.close();
         }

         GL11.glDrawArrays(5, 0, 4);
      }
   }

   public static void textureRegionRotated(int glTex, float cx, float cy, float w, float h, float angle, float alpha, int tint,
                                           float u0, float v0, float u1, float v1) {
      if (broken || glTex == 0 || alpha <= 0.002F) return;
      GLProgram p = texProgram;
      applyCommon(p);
      GL11.glBindTexture(3553, glTex);
      p.set1i("uTex", 0);
      p.set4("uColor", (tint >> 16 & 0xFF) / 255.0F, (tint >> 8 & 0xFF) / 255.0F, (tint & 0xFF) / 255.0F, alpha);
      p.set1i("uMode", 2);
      p.set1("uMaskRadius", -1.0F);
      float pcx = sx(cx), pcy = sy(cy);
      float hw = px(w) / 2.0F, hh = px(h) / 2.0F;
      float c = (float) Math.cos(angle), s = (float) Math.sin(angle);
      try (MemoryStack stack = MemoryStack.stackPush()) {
         FloatBuffer buf = stack.mallocFloat(16);
         float[][] k = {{-hw, -hh, u0, v0}, {hw, -hh, u1, v0}, {-hw, hh, u0, v1}, {hw, hh, u1, v1}};
         for (float[] q : k) {
            buf.put(pcx + q[0] * c - q[1] * s).put(pcy + q[0] * s + q[1] * c).put(q[2]).put(q[3]);
         }
         buf.flip();
         GL30.glBindVertexArray(vao);
         GL15.glBindBuffer(34962, vbo);
         GL15.glBufferSubData(34962, 0L, buf);
      }
      GL11.glDrawArrays(5, 0, 4);
   }

   static void texturePx(int glTex, float pxX, float pxY, int texW, int texH, int color, int mode) {
      if (!broken && glTex != 0) {
         GLProgram p = texProgram;
         applyCommon(p);
         GL11.glBindTexture(3553, glTex);
         p.set1i("uTex", 0);
         p.color("uColor", color, 1.0F);
         p.set1i("uMode", mode);
         p.set1("uMaskRadius", -1.0F);
         quad(pxX, pxY, pxX + texW, pxY + texH, 0.0F, 0.0F, 1.0F, 1.0F);
      }
   }

   public static void beginLayer() {
      if (!broken) {
         if (layer == null) {
            layer = new MenuGL.Layer();
            temp = new MenuGL.Layer();
         }

         layer.ensure(viewW, viewH);
         GL30.glBindFramebuffer(36160, layer.fbo);
         GL11.glViewport(0, 0, viewW, viewH);
         GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
         GL11.glClear(16384);
      }
   }

   public static void endLayer(float opacity, float blur, float layerScale, float pivotX, float pivotY) {
      if (!broken) {
         float sigma = px(blur);
         int main = LegacyGL.mainFramebufferId();
         GL20.glUseProgram(blurProgram.id);
         blurProgram.set2("uView", viewW, viewH);
         blurProgram.set1i("uTex", 0);
         int source = layer.tex;
         if (sigma >= 0.05F) {
            temp.ensure(viewW, viewH);
            GL30.glBindFramebuffer(36160, temp.fbo);
            GL11.glClearColor(0.0F, 0.0F, 0.0F, 0.0F);
            GL11.glClear(16384);
            GL11.glBindTexture(3553, layer.tex);
            blurProgram.set2("uDir", 1.0F, 0.0F);
            blurProgram.set1("uSigma", sigma);
            blurProgram.set1("uOpacity", 1.0F);
            GL11.glDisable(3042);
            quad(0.0F, 0.0F, viewW, viewH, 0.0F, 1.0F, 1.0F, 0.0F);
            GL11.glEnable(3042);
            source = temp.tex;
         }

         GL30.glBindFramebuffer(36160, main);
         GL11.glViewport(0, 0, viewW, viewH);
         GL11.glBindTexture(3553, source);
         blurProgram.set2("uDir", 0.0F, 1.0F);
         blurProgram.set1("uSigma", sigma);
         blurProgram.set1("uOpacity", opacity);
         float cx = sx(pivotX);
         float cy = sy(pivotY);
         float x0 = cx + (0.0F - cx) * layerScale;
         float y0 = cy + (0.0F - cy) * layerScale;
         float x1 = cx + (viewW - cx) * layerScale;
         float y1 = cy + (viewH - cy) * layerScale;
         quad(x0, y0, x1, y1, 0.0F, 1.0F, 1.0F, 0.0F);
      }
   }

   public static int uploadNearestRGBA(ByteBuffer data, int w, int h) {
      return uploadRGBA(data, w, h, false);
   }

   static int uploadR8(ByteBuffer data, int w, int h, boolean linear) {
      int tex = GL11.glGenTextures();
      GL11.glBindTexture(3553, tex);
      GL11.glTexImage2D(3553, 0, 33321, w, h, 0, 6403, 5121, data);
      params(linear);
      return tex;
   }

   static int uploadRGBA(ByteBuffer data, int w, int h, boolean linear) {
      int tex = GL11.glGenTextures();
      GL11.glBindTexture(3553, tex);
      GL11.glTexImage2D(3553, 0, 32856, w, h, 0, 6408, 5121, data);
      params(linear);
      return tex;
   }

   private static void params(boolean linear) {
      int f = linear ? 9729 : 9728;
      GL11.glTexParameteri(3553, 10241, f);
      GL11.glTexParameteri(3553, 10240, f);
      GL11.glTexParameteri(3553, 10242, 33071);
      GL11.glTexParameteri(3553, 10243, 33071);
   }

   static void deleteTexture(int tex) {
      if (tex != 0) {
         GL11.glDeleteTextures(tex);
      }
   }

   static final class Layer {
      int fbo;
      int tex;
      int w;
      int h;

      void ensure(int width, int height) {
         if (this.fbo == 0 || this.w != width || this.h != height) {
            if (this.fbo == 0) {
               this.fbo = GL30.glGenFramebuffers();
               this.tex = GL11.glGenTextures();
            }

            this.w = width;
            this.h = height;
            GL11.glBindTexture(3553, this.tex);
            GL11.glTexImage2D(3553, 0, 32856, width, height, 0, 6408, 5121, (ByteBuffer)null);
            GL11.glTexParameteri(3553, 10241, 9729);
            GL11.glTexParameteri(3553, 10240, 9729);
            GL11.glTexParameteri(3553, 10242, 33069);
            GL11.glTexParameteri(3553, 10243, 33069);
            GL30.glBindFramebuffer(36160, this.fbo);
            GL30.glFramebufferTexture2D(36160, 36064, 3553, this.tex, 0);
         }
      }
   }

   public static final class Shape {
      float x;
      float y;
      float w;
      float h;
      float radius;
      int fill;
      int border;
      float borderW;
      int shadow;
      float shadowBlur;
      float shadowX;
      float shadowY;
      float shadowSpread;
      float spotX;
      float spotY;
      float spotR;
      int spotColor;

      MenuGL.Shape reset(float x, float y, float w, float h, float radius) {
         this.x = x;
         this.y = y;
         this.w = w;
         this.h = h;
         this.radius = radius;
         this.fill = 0;
         this.border = 0;
         this.borderW = 0.0F;
         this.shadow = 0;
         this.shadowBlur = 0.0F;
         this.shadowX = 0.0F;
         this.shadowY = 0.0F;
         this.shadowSpread = 0.0F;
         this.spotR = 0.0F;
         this.spotColor = 0;
         return this;
      }

      public MenuGL.Shape fill(int argb) {
         this.fill = argb;
         return this;
      }

      public MenuGL.Shape border(int argb, float width) {
         this.border = argb;
         this.borderW = width;
         return this;
      }

      public MenuGL.Shape shadow(int argb, float blur, float offX, float offY, float spread) {
         this.shadow = argb;
         this.shadowBlur = blur;
         this.shadowX = offX;
         this.shadowY = offY;
         this.shadowSpread = spread;
         return this;
      }

      public MenuGL.Shape spot(float cx, float cy, float r, int argb) {
         this.spotX = cx;
         this.spotY = cy;
         this.spotR = r;
         this.spotColor = argb;
         return this;
      }

      public void draw() {
         if (!MenuGL.broken && !(this.w <= 0.0F) && !(this.h <= 0.0F)) {
            GLProgram p = MenuGL.shapeProgram;
            MenuGL.applyCommon(p);
            float x0 = MenuGL.sx(this.x);
            float y0 = MenuGL.sy(this.y);
            float pw = MenuGL.px(this.w);
            float ph = MenuGL.px(this.h);
            p.set4("uRect", x0, y0, pw, ph);
            p.set1("uRadius", MenuGL.px(this.radius));
            p.color("uFill", this.fill, 1.0F);
            p.color("uBorder", this.border, 1.0F);
            p.set1("uBorderW", MenuGL.px(this.borderW));
            p.color("uShadow", this.shadow, 1.0F);
            p.set4("uShadowGeo", MenuGL.px(this.shadowX), MenuGL.px(this.shadowY), MenuGL.px(this.shadowBlur), MenuGL.px(this.shadowSpread));
            p.set3("uSpot", MenuGL.sx(this.spotX), MenuGL.sy(this.spotY), MenuGL.px(this.spotR));
            p.color("uSpotColor", this.spotColor, 1.0F);
            float pad = this.shadow >>> 24 != 0
               ? MenuGL.px(this.shadowBlur * 1.6F + this.shadowSpread) + Math.max(Math.abs(MenuGL.px(this.shadowX)), Math.abs(MenuGL.px(this.shadowY))) + 2.0F
               : 2.0F;
            MenuGL.quad(x0 - pad, y0 - pad, x0 + pw + pad, y0 + ph + pad, 0.0F, 0.0F, 1.0F, 1.0F);
         }
      }
   }
}
