package dev.wtfpolar.menu.gfx;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D.Double;
import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;
import org.lwjgl.system.MemoryUtil;

public final class IconCache {
   private static final Map<String, int[]> CACHE = new HashMap<>();

   private IconCache() {
   }

   public static void draw(IconCache.Kind kind, float size, float cx, float cy, int color) {
      int px = Math.max(4, Math.round(MenuGL.px(size)));
      String key = kind.name() + px;
      int[] tex = CACHE.get(key);
      if (tex == null) {
         tex = new int[]{render(kind, px), px};
         CACHE.put(key, tex);
      }

      float x = Math.round(MenuGL.sx(cx) - px / 2.0F);
      float y = Math.round(MenuGL.sy(cy) - px / 2.0F);
      MenuGL.texturePx(tex[0], x, y, px, px, color, 0);
   }

   private static int render(IconCache.Kind kind, int px) {
      BufferedImage img = new BufferedImage(px, px, 2);
      Graphics2D g = img.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      double s = px / 24.0;
      switch (kind) {
         case CUBE:
            Double top = new Double();
            top.moveTo(12.0 * s, 2.2 * s);
            top.lineTo(20.6 * s, 6.9 * s);
            top.lineTo(12.0 * s, 11.6 * s);
            top.lineTo(3.4 * s, 6.9 * s);
            top.closePath();
            Double left = new Double();
            left.moveTo(3.4 * s, 8.6 * s);
            left.lineTo(11.1 * s, 12.9 * s);
            left.lineTo(11.1 * s, 21.6 * s);
            left.lineTo(3.4 * s, 17.3 * s);
            left.closePath();
            Double right = new Double();
            right.moveTo(20.6 * s, 8.6 * s);
            right.lineTo(12.9 * s, 12.9 * s);
            right.lineTo(12.9 * s, 21.6 * s);
            right.lineTo(20.6 * s, 17.3 * s);
            right.closePath();
            g.setColor(new Color(255, 255, 255, 150));
            g.fill(top);
            g.setColor(Color.WHITE);
            g.fill(left);
            g.fill(right);
            g.setStroke(new BasicStroke((float)(1.6 * s), 1, 1));
            g.draw(top);
            break;
         case MICROSOFT:
            double q = 9.6 * s;
            double gap = 1.0 * s;
            double o = (px - (q * 2.0 + gap)) / 2.0;
            g.setColor(new Color(15880226));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(o, o, q, q, s * 0.6, s * 0.6));
            g.setColor(new Color(8370688));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(o + q + gap, o, q, q, s * 0.6, s * 0.6));
            g.setColor(new Color(42223));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(o, o + q + gap, q, q, s * 0.6, s * 0.6));
            g.setColor(new Color(16759040));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(o + q + gap, o + q + gap, q, q, s * 0.6, s * 0.6));
            break;
         case GHOST:
            g.setColor(Color.WHITE);
            g.fill(GhostShape.area(0.0, 0.0, px, true));
            break;
         case POWER:
            BasicStroke ring = new BasicStroke((float)(2.7 * s), 1, 1);
            g.setColor(new Color(255, 255, 255, 60));
            g.fill(new java.awt.geom.Ellipse2D.Double(4.4 * s, 4.4 * s, 15.2 * s, 15.2 * s));
            g.setColor(Color.WHITE);
            g.setStroke(ring);
            g.draw(new java.awt.geom.Ellipse2D.Double(3.2 * s, 3.2 * s, 17.6 * s, 17.6 * s));
            g.draw(new java.awt.geom.Line2D.Double(12.0 * s, 4.6 * s, 12.0 * s, 11.6 * s));
      }

      g.dispose();
      return uploadRGBA(img);
   }

   static int uploadRGBA(BufferedImage img) {
      int w = img.getWidth();
      int h = img.getHeight();
      int[] argb = img.getRGB(0, 0, w, h, null, 0, w);
      ByteBuffer buf = MemoryUtil.memAlloc(w * h * 4);

      for (int v : argb) {
         buf.put((byte)(v >> 16)).put((byte)(v >> 8)).put((byte)v).put((byte)(v >>> 24));
      }

      buf.flip();
      int tex = MenuGL.uploadRGBA(buf, w, h, true);
      MemoryUtil.memFree(buf);
      return tex;
   }

   public static enum Kind {
      CUBE,
      MICROSOFT,
      GHOST,
      POWER;
   }
}
