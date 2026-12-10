package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.Render2D;

import java.awt.Color;

public final class ThemeColors {
   public static int rgb = new Color(15, 14, 17, 184).getRGB();
   public static int rgb2 = new Color(255, 255, 255, 3).getRGB();
   public static int rgb3 = new Color(255, 255, 255, 5).getRGB();
   public static int __ = new Color(255, 255, 255, 10).getRGB();
   public static int rgb4 = new Color(255, 255, 255, 20).getRGB();
   public static int count = -1;
   public static int rgb5 = new Color(255, 255, 255, 184).getRGB();
   public static int rgb6 = new Color(255, 255, 255, 122).getRGB();
   public static int rgb7 = new Color(255, 255, 255, 61).getRGB();
   public static int count4 = -12092417;
   public static int count2 = 285212671;

   public static void drawIconGlyph(String text, float value, float value2, float value3, int count3) {
      UiTheme.drawIconCentered(text, value, value2 - 0.5F, value3, count3);
   }

   private ThemeColors() {
   }

   public static void drawCornerMark(float value, float value2, float value3, float value4) {
      Render2D.drawCornerBracket(value + value3 - 9.0F, value2 + value4 - 9.0F, 5.0F, 2.5F, 0.6F, 2, count2);
   }

   public static void drawFramedBlur(float value, float value2, float value3, float value4, float value5) {
      Render2D.drawBlur2(value, value2, value3, value4, value5);
      Render2D.drawOutline2(value, value2, value3, value4, value5, 0.5F, rgb3);
   }

   public static void drawDivider(float value, float value2, float value3) {
      Render2D.drawRect2(value, value2 - value3 / 2.0F, 0.5F, value3, 0.25F, __);
   }

   public static float max2(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   public static void drawGlyphIcon(float value, float value2, float value3, float value4, int count3) {
      float value5 = value - value3 / 2.0F;
      float value6 = value2 - value3 / 2.0F;
      float value7 = max2(value4);
      if (value7 < 0.004F) {
         Render2D.drawOutline360Spans(value5, value6, value3, value3, value3 / 2.0F, 1.0F, rgb3);
      } else {
         Render2D.drawOutline360Spans(
            value5,
            value6,
            value3,
            value3,
            value3 / 2.0F,
            1.0F,
            rgb3,
            ArcColorSpan.of(90.0F - value7 * 360.0F, 90.0F, count3)
         );
         if (value7 < 0.996F) {
            float value8 = value3 / 2.0F - 0.5F;
            double toRadians2 = Math.toRadians(value7 * 360.0);
            Render2D.drawCircle2(value, value2 - value8, 0.5F, 0.25F, count3);
            Render2D.drawCircle2(
               value + value8 * (float)Math.sin(toRadians2), value2 - value8 * (float)Math.cos(toRadians2), 0.5F, 0.25F, count3
            );
         }
      }
   }
}
