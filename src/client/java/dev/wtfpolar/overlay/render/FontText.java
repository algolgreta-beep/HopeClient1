package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.util.FormattedText;
import dev.wtfpolar.overlay.render.Render2D;

import net.minecraft.client.gui.DrawContext;
import net.minecraft.text.Text;

public final class FontText {
   public static void drawTextShadowed(
      FontFace fontFace,
      String text2,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6
   ) {
      Render2D.drawTextShadowedRaw(
         fontFace.getResourceName(), text2, value, value2, value3, count, value4, value5, value6
      );
   }

   private FontText() {
   }

   public static void drawTextWithShadow(
      FontFace fontFace,
      String text2,
      float value,
      float value2,
      float value3,
      int count,
      int count2,
      float value4
   ) {
      Render2D.drawMsdf(fontFace.getResourceName(), text2, value + value4, value2 + value4, value3, count2);
      Render2D.drawMsdf(fontFace.getResourceName(), text2, value, value2, value3, count);
   }

   public static float textWidth(FontFace fontFace, String text2, float value) {
      return Render2D.measureText(fontFace.getResourceName(), text2, value);
   }

   public static void drawText(FontFace fontFace, String text2, float value, float value2, float value3, int count) {
      Render2D.drawMsdf(fontFace.getResourceName(), text2, value, value2, value3, count);
   }

   public static void drawTextSoftShadow(FontFace fontFace, String text2, float value, float value2, float value3, int count) {
      float value4 = Math.max(0.5F, value3 / 16.0F);
      float value5 = Math.round(value4 * 2.0F) / 2.0F;
      int count2 = shadowAlpha(count);
      drawTextWithShadow(fontFace, text2, value, value2, value3, count, count2, value5);
   }

   private static int shadowAlpha(int count) {
      int count2 = count >>> 24 & 0xFF;
      int count3 = Math.round(count2 * 0.55F);
      return count3 << 24;
   }

   public static void drawFormatted(FontFace fontFace, Text newText, float value, float value2, float value3, int count) {
      StringBuilder stringBuilder = new StringBuilder();

      for (FormattedText.FormattedTextEntry formattedTextEntry : FormattedText.fromText(newText, count)) {
         if (formattedTextEntry.obfuscated()) {
            Render2D.drawTextPerGlyph(
               fontFace.getResourceName(),
               formattedTextEntry.text(),
               value + textWidth(fontFace, stringBuilder.toString(), value3),
               value2,
               value3,
               formattedTextEntry.color() & 16777215 | count & 0xFF000000
            );
         } else {
            drawText(
               fontFace,
               formattedTextEntry.text(),
               value + textWidth(fontFace, stringBuilder.toString(), value3),
               value2,
               value3,
               formattedTextEntry.color() & 16777215 | count & 0xFF000000
            );
         }

         stringBuilder.append(formattedTextEntry.text());
      }
   }

   public static void drawTextIn(
      DrawContext drawContext, FontFace fontFace, String text2, float value, float value2, float value3, int count
   ) {
      Render2D.begin(drawContext);
      drawText(fontFace, text2, value, value2, value3, count);
      Render2D.end();
   }

   public static void drawTextClipped(
      FontFace fontFace,
      String text2,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8
   ) {
      Render2D.drawTextClippedProtected(
         fontFace.getResourceName(),
         text2,
         value,
         value2,
         value3,
         count,
         value4,
         value5,
         value6,
         value7,
         value8
      );
   }

   public static void drawTextFaded(
      FontFace fontFace,
      String text2,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6,
      boolean flag,
      boolean flag2
   ) {
      Render2D.drawTextFadedRaw(
         fontFace.getResourceName(),
         text2,
         value,
         value2,
         value3,
         count,
         value4,
         value5,
         value6,
         flag,
         flag2
      );
   }

   public static void drawTextGradient(
      FontFace fontFace,
      String text2,
      float value,
      float value2,
      float value3,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      Render2D.drawTextGradientRaw(
         fontFace.getResourceName(), text2, value, value2, value3, count, count2, count3, count4
      );
   }

   public static void drawTextCentered(FontFace fontFace, String text2, float value, float value2, float value3, int count) {
      float value4 = textWidth(fontFace, text2, value3);
      drawText(fontFace, text2, value - value4 * 0.5F, value2, value3, count);
   }
}
