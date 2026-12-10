package dev.wtfpolar.overlay.render;

import java.awt.Font;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntFunction;
import java.util.function.Supplier;

public final class SystemFontProvider {
   private static final FontRenderContext fontRenderContext = new FontRenderContext(
      new AffineTransform(), RenderingHints.VALUE_TEXT_ANTIALIAS_ON, RenderingHints.VALUE_FRACTIONALMETRICS_OFF
   );
   private final String text;
   private final Supplier<Font> supplier;
   private final List<Supplier<Font>> fonts;
   private final List<Font> fonts2;
   private final IntFunction<List<Font>> intFunction;
   private final Map<Integer, Font> fontByKey = new HashMap<>();
   private Font font4;

   private static boolean canRender(Font font, int count) {
      try {
         if (font != null && font.canDisplay(count)) {
            GlyphVector glyphVector = font.createGlyphVector(fontRenderContext, new String(Character.toChars(count)));
            return glyphVector.getNumGlyphs() > 0 && glyphVector.getGlyphCode(0) != font.getMissingGlyphCode();
         } else {
            return false;
         }
      } catch (IllegalArgumentException exception) {
         return false;
      }
   }

   public SystemFontProvider(String text2, Supplier<Font> supplier2, List<Supplier<Font>> list, IntFunction<List<Font>> intFunction2) {
      this.text = text2;
      this.supplier = supplier2;
      this.fonts = new ArrayList<>(list);
      this.fonts2 = new ArrayList<>(list.size());

      for (int index = 0; index < list.size(); index++) {
         this.fonts2.add(null);
      }

      this.intFunction = intFunction2;
   }

   static String getPSName2(Font font) {
      return font == null ? "missing" : font.getPSName() + "/" + font.getFontName(Locale.ROOT);
   }

   Font getComputeIfAbsent(int count) {
      return this.fontByKey.computeIfAbsent(count, this::fontFor);
   }

   private Font fontFor(int count) {
      if (!Character.isValidCodePoint(count)) {
         return this.getPrimary();
      }

      Font font = this.getPrimary();
      if (canRender(font, count)) {
         return font;
      }

      for (int index = 0; index < this.fonts.size(); index++) {
         Font font2 = this.fonts2.get(index);
         if (font2 == null) {
            font2 = this.fonts.get(index).get();
            this.fonts2.set(index, font2);
         }

         if (canRender(font2, count)) {
            return font2;
         }
      }

      if (this.intFunction != null) {
         for (Font font3 : this.intFunction.apply(count)) {
            if (canRender(font3, count)) {
               return font3;
            }
         }
      }

      return font;
   }

   Font getPrimary() {
      if (this.font4 == null) {
         this.font4 = this.supplier.get();
      }

      return this.font4;
   }

   public String getText() {
      return this.text;
   }
}
