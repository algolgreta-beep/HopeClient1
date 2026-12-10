package dev.wtfpolar.menu.gfx;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.LineMetrics;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import org.lwjgl.system.MemoryUtil;

public final class TextCache {
   private static final float GAMMA = 0.82F;
   private static final int PAD = 2;
   private static final FontRenderContext FRC = new FontRenderContext(null, true, true);
   private static final Map<String, TextCache.Glyphs> CACHE = new LinkedHashMap<String, TextCache.Glyphs>(256, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, TextCache.Glyphs> eldest) {
         if (this.size() > 600) {
            MenuGL.deleteTexture(eldest.getValue().tex);
            return true;
         } else {
            return false;
         }
      }
   };
   private static final Map<String, Font> SIZED = new HashMap<>();
   private static final Map<String, float[]> METRICS = new HashMap<>();

   private TextCache() {
   }

   private static Font font(TextCache.Face face, float pxSize) {
      if (face.base == null) {
         try (InputStream in = TextCache.class.getResourceAsStream("/assets/client/fonts/menu/" + face.file)) {
            face.base = Font.createFont(0, in);
         } catch (Exception var7) {
            face.base = new Font("SansSerif", face == TextCache.Face.SEMIBOLD ? 1 : 0, 12);
         }
      }

      String key = face.name() + pxSize;
      Font f = SIZED.get(key);
      if (f == null) {
         f = face.base.deriveFont(pxSize);
         SIZED.put(key, f);
      }

      return f;
   }

   private static final Map<String, Font> FALLBACK_BASE = new HashMap<>();

   private static Font fontFor(TextCache.Face face, float pxSize, String text) {
      Font f = font(face, pxSize);
      if (face == TextCache.Face.ICONS || face == TextCache.Face.FA || text == null || f.canDisplayUpTo(text) < 0) {
         return f;
      }
      String file = face == TextCache.Face.SEMIBOLD ? "Inter-SemiBold.otf" : "Inter-Medium.otf";
      Font base = FALLBACK_BASE.get(file);
      if (base == null) {
         try (InputStream in = TextCache.class.getResourceAsStream("/assets/apple/fonts/inter/" + file)) {
            base = Font.createFont(0, in);
         } catch (Exception e) {
            base = new Font("SansSerif", face == TextCache.Face.SEMIBOLD ? 1 : 0, 12);
         }
         FALLBACK_BASE.put(file, base);
      }
      String key = "fb_" + file + pxSize;
      Font sized = SIZED.get(key);
      if (sized == null) {
         sized = base.deriveFont(pxSize);
         SIZED.put(key, sized);
      }
      return sized;
   }

   private static float snapSize(float px) {
      return Math.round(px * 4.0F) / 4.0F;
   }

   public static float[] metrics(TextCache.Face face, float pxSize) {
      pxSize = snapSize(pxSize);
      String key = face.name() + pxSize;
      float[] m = METRICS.get(key);
      if (m == null) {
         Font f = font(face, pxSize);
         LineMetrics lm = f.getLineMetrics("Hg", FRC);
         float cap = (float)new TextLayout(face == TextCache.Face.ICONS ? "\ue8b8" : "H", f, FRC).getBounds().getHeight();
         m = new float[]{lm.getAscent(), lm.getDescent(), cap};
         METRICS.put(key, m);
      }

      return m;
   }

   public static float width(TextCache.Face face, float pxSize, String text) {
      if (text != null && !text.isEmpty()) {
         pxSize = snapSize(pxSize);
         return new TextLayout(text, fontFor(face, pxSize, text), FRC).getAdvance();
      } else {
         return 0.0F;
      }
   }

   public static TextCache.Glyphs get(TextCache.Face face, float pxSize, String text) {
      pxSize = snapSize(pxSize);
      String key = face.ordinal() + "|" + pxSize + "|" + text;
      TextCache.Glyphs g = CACHE.get(key);
      if (g != null) {
         return g;
      } else {
         g = new TextCache.Glyphs();
         Font f = fontFor(face, pxSize, text);
         TextLayout layout = new TextLayout(text, f, FRC);
         float[] m = metrics(face, pxSize);
         Rectangle2D bounds = layout.getBounds();
         float left = (float)Math.min(0.0, Math.floor(bounds.getX()));
         g.advance = layout.getAdvance();
         g.ascent = m[0];
         g.w = (int)Math.ceil(Math.max((double)g.advance, bounds.getMaxX()) - left) + 4;
         g.h = (int)Math.ceil(m[0] + m[1]) + 4;
         g.inkX = (float)(2.0F - left + bounds.getCenterX());
         g.inkY = (float)(2.0F + m[0] + bounds.getCenterY());
         BufferedImage img = new BufferedImage(g.w, g.h, 2);
         Graphics2D g2 = img.createGraphics();
         g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
         g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
         g2.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
         g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
         g2.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
         g2.setColor(Color.WHITE);
         layout.draw(g2, 2.0F - left, 2.0F + m[0]);
         g2.dispose();
         g.tex = upload(img);
         CACHE.put(key, g);
         return g;
      }
   }

   static int upload(BufferedImage img) {
      int w = img.getWidth();
      int h = img.getHeight();
      int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
      ByteBuffer buf = MemoryUtil.memAlloc(w * h);

      for (int v : argb) {
         float a = (v >>> 24) / 255.0F;
         buf.put((byte)Math.round(Math.pow(a, 0.82F) * 255.0));
      }

      buf.flip();
      int tex = MenuGL.uploadR8(buf, w, h, true);
      MemoryUtil.memFree(buf);
      return tex;
   }

   public static float draw(TextCache.Face face, float size, String text, float x, float baselineY, int color, TextCache.Align align) {
      if (text != null && !text.isEmpty() && color >>> 24 != 0) {
         float pxSize = MenuGL.px(size);
         TextCache.Glyphs g = get(face, pxSize, text);
         float px = MenuGL.sx(x);
         if (align == TextCache.Align.CENTER) {
            px -= g.advance / 2.0F;
         } else if (align == TextCache.Align.RIGHT) {
            px -= g.advance;
         }

         float py = MenuGL.sy(baselineY) - g.ascent - 2.0F;
         MenuGL.texturePx(g.tex, Math.round(px - 2.0F), Math.round(py), g.w, g.h, color, 1);
         return g.advance / MenuGL.scale;
      } else {
         return 0.0F;
      }
   }

   public static float drawMiddle(TextCache.Face face, float size, String text, float x, float centerY, int color, TextCache.Align align) {
      float cap = metrics(face, MenuGL.px(size))[2] / MenuGL.scale;
      return draw(face, size, text, x, centerY + cap / 2.0F, color, align);
   }

   public static float measure(TextCache.Face face, float size, String text) {
      return width(face, MenuGL.px(size), text) / MenuGL.scale;
   }

   public static void icon(int codepoint, float size, float cx, float cy, int color) {
      icon(TextCache.Face.ICONS, codepoint, size, cx, cy, color);
   }

   public static void icon(TextCache.Face face, int codepoint, float size, float cx, float cy, int color) {
      if (color >>> 24 != 0) {
         String s = new String(Character.toChars(codepoint));
         TextCache.Glyphs g = get(face, MenuGL.px(size), s);
         float px = MenuGL.sx(cx) - g.inkX;
         float py = MenuGL.sy(cy) - g.inkY;
         MenuGL.texturePx(g.tex, Math.round(px), Math.round(py), g.w, g.h, color, 1);
      }
   }

   public static enum Align {
      LEFT,
      CENTER,
      RIGHT;
   }

   public static enum Face {
      REGULAR("GoogleSans-Regular.ttf"),
      MEDIUM("GoogleSans-Medium.ttf"),
      SEMIBOLD("GoogleSans-SemiBold.ttf"),
      ICONS("MaterialIcons-Regular.ttf"),
      FA("fa-solid-900.ttf");

      final String file;
      Font base;

      private Face(String file) {
         this.file = file;
      }
   }

   public static final class Glyphs {
      int tex;
      int w;
      int h;
      float advance;
      float ascent;
      float inkX;
      float inkY;
   }
}
