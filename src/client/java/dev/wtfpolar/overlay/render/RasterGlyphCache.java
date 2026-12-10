package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.FontTexture;

import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphMetrics;
import java.awt.font.GlyphVector;
import java.awt.font.LineMetrics;
import java.awt.geom.AffineTransform;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.text.Bidi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;

public final class RasterGlyphCache implements AutoCloseable {
   private final SystemFontProvider systemFontProvider;
   private final float value;
   private final int count;
   private final int count2;
   private final FontRenderContext fontRenderContext;
   private final Map<RasterGlyphCache.RasterGlyphCacheEntry, RasterGlyph> rasterGlyphByKey = new HashMap<>();
   private final Map<Font, Font> fontByKey = new HashMap<>();
   private final Map<String, RasterTextLayout> rasterTextLayoutByKey = new LinkedHashMap<String, RasterTextLayout>(256, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, RasterTextLayout> rasterTextLayout2) {
         return this.size() > 1024;
      }
   };
   private final Map<String, Float> floatByKey = new LinkedHashMap<String, Float>(256, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<String, Float> floatValue) {
         return this.size() > 1024;
      }
   };
   private final List<FontTexture> fontTextures = new ArrayList<>();
   private final float round2;
   private final float round3;
   private final float max2;

   public void flushTextures() {
      for (FontTexture fontTexture : this.fontTextures) {
         fontTexture.flushDirty();
      }
   }

   private FontTexture.FontTextureEntry allocate(int count3, int count4) {
      for (FontTexture fontTexture : this.fontTextures) {
         FontTexture.FontTextureEntry fontTextureEntry = fontTexture.allocate(count3, count4);
         if (fontTextureEntry != null) {
            return fontTextureEntry;
         }
      }

      FontTexture fontTexture2 = new FontTexture(512);
      this.fontTextures.add(fontTexture2);
      return fontTexture2.allocate(count3, count4);
   }

   private RasterTextLayout buildLayout(String text2) {
      Map<FontTexture, List<RasterGlyphQuad>> linkedHashMap = new LinkedHashMap<>();
      float value2 = 0.0F;
      float value3 = 0.0F;
      float value4 = 0.0F;
      float round22 = this.round2;
      int count3 = 0;

      while (count3 < text2.length()) {
         int codePointAt2 = text2.codePointAt(count3);
         if (codePointAt2 == 10) {
            count3 += Character.charCount(codePointAt2);
            value4 = Math.max(value4, value2);
            value2 = 0.0F;
            value3 += this.round3;
         } else if (codePointAt2 == 9) {
            count3 += Character.charCount(codePointAt2);
            value2 += this.glyphFor(9).advance();
         } else if (Character.isISOControl(codePointAt2)) {
            count3 += Character.charCount(codePointAt2);
         } else {
            Font font = this.fontFor(codePointAt2);
            int count4 = count3;
            count3 += Character.charCount(codePointAt2);

            while (count3 < text2.length()) {
               int codePointAt3 = text2.codePointAt(count3);
               if (codePointAt3 == 10 || codePointAt3 == 9 || Character.isISOControl(codePointAt3)) {
                  break;
               }

               Font font2 = this.fontFor(codePointAt3);
               if (!SystemFontProvider.getPSName2(font).equals(SystemFontProvider.getPSName2(font2))) {
                  break;
               }

               count3 += Character.charCount(codePointAt3);
            }

            RasterGlyphCache.RasterGlyphCacheEntry3 codePointAt3 = this.layoutWithFont(font, text2.substring(count4, count3));

            for (RasterGlyphCache.RasterGlyphCacheEntry2 rasterGlyphCacheEntry2 : codePointAt3.glyphs()) {
               RasterGlyph rasterGlyph = rasterGlyphCacheEntry2.glyph();
               if (rasterGlyph.drawable()) {
                  float x2 = value2 + rasterGlyphCacheEntry2.x() + rasterGlyph.xOffset();
                  float y2 = round22 + value3 + rasterGlyphCacheEntry2.y() + rasterGlyph.yOffset();
                  float width2 = x2 + rasterGlyph.width();
                  float height2 = y2 + rasterGlyph.height();
                  linkedHashMap.computeIfAbsent(rasterGlyph.page(), fontTexture -> new ArrayList<>())
                     .add(
                        new RasterGlyphQuad(
                           rasterGlyph.page(),
                           x2,
                           y2,
                           width2,
                           height2,
                           rasterGlyph.u0(),
                           rasterGlyph.v0(),
                           rasterGlyph.u1(),
                           rasterGlyph.v1()
                        )
                     );
               }
            }

            value2 += codePointAt3.advance();
         }
      }

      value4 = Math.max(value4, value2);
      List<RasterTextLayout.RasterTextLayoutEntry> local1478_7x = new ArrayList<>(linkedHashMap.size());

      for (Entry<FontTexture, List<RasterGlyphQuad>> list : linkedHashMap.entrySet()) {
         local1478_7x.add(new RasterTextLayout.RasterTextLayoutEntry(list.getKey(), list.getValue()));
      }

      return new RasterTextLayout(local1478_7x, value4, value3 + this.round3);
   }

   private float measureWithFont(Font font, String text2) {
      if (text2 != null && !text2.isEmpty()) {
         Font font2 = this.getComputeIfAbsent(font);
         char[] charArray = text2.toCharArray();
         int requiresBidi2 = Bidi.requiresBidi(charArray, 0, charArray.length) && new Bidi(text2, -2).isRightToLeft() ? 1 : 0;
         GlyphVector glyphVector = font2.layoutGlyphVector(this.fontRenderContext, charArray, 0, charArray.length, requiresBidi2);
         int numGlyphs = glyphVector.getNumGlyphs();
         if (numGlyphs == 0) {
            return 0.0F;
         }

         float value2 = Math.abs((float)glyphVector.getGlyphPosition(numGlyphs).getX() / this.count);
         return value2 > 0.0F ? value2 : (float)font2.getStringBounds(text2, this.fontRenderContext).getWidth() / this.count;
      } else {
         return 0.0F;
      }
   }

   RasterGlyphCache.RasterGlyphCacheEntry3 layoutWithFont(Font font, String text2) {
      if (text2 != null && !text2.isEmpty()) {
         Font font2 = this.getComputeIfAbsent(font);
         char[] charArray = text2.toCharArray();
         int requiresBidi2 = Bidi.requiresBidi(charArray, 0, charArray.length) && new Bidi(text2, -2).isRightToLeft() ? 1 : 0;
         GlyphVector glyphVector = font2.layoutGlyphVector(this.fontRenderContext, charArray, 0, charArray.length, requiresBidi2);
         int numGlyphs = glyphVector.getNumGlyphs();
         if (numGlyphs == 0) {
            return RasterGlyphCache.RasterGlyphCacheEntry3.EMPTY;
         }

         List<RasterGlyphCache.RasterGlyphCacheEntry2> arrayList = new ArrayList<>(numGlyphs);
         float value2 = 0.0F;
         float value3 = 0.0F;

         for (int index = 0; index < numGlyphs; index++) {
            Point2D glyphPosition = glyphVector.getGlyphPosition(index);
            Point2D glyphPosition2 = glyphVector.getGlyphPosition(index + 1);
            float x2 = (float)glyphPosition.getX() / this.count;
            float rasterGlyphCacheEntry2 = (float)glyphPosition.getY() / this.count;
            float value6 = Math.abs((float)(glyphPosition2.getX() - glyphPosition.getX()) / this.count);
            RasterGlyph rasterGlyph = this.getGlyph(font, glyphVector.getGlyphCode(index), value6);
            if (rasterGlyph.drawable()) {
               value2 = Math.min(value2, x2 + rasterGlyph.xOffset());
               value3 = Math.max(value3, x2 + rasterGlyph.xOffset() + rasterGlyph.width());
            } else {
               value3 = Math.max(value3, x2 + rasterGlyph.advance());
            }

            arrayList.add(new RasterGlyphCache.RasterGlyphCacheEntry2(rasterGlyph, x2, rasterGlyphCacheEntry2));
         }

         float value4 = Math.max(Math.abs((float)glyphVector.getGlyphPosition(numGlyphs).getX() / this.count), value3 - value2);
         float value5 = value2 < 0.0F ? -value2 : 0.0F;
         if (value5 > 0.0F) {
            List<RasterGlyphCache.RasterGlyphCacheEntry2> arrayList2 = new ArrayList<>(arrayList.size());

            for (RasterGlyphCache.RasterGlyphCacheEntry2 rasterGlyphCacheEntry2 : arrayList) {
               arrayList2.add(new RasterGlyphCache.RasterGlyphCacheEntry2(rasterGlyphCacheEntry2.glyph(), rasterGlyphCacheEntry2.x() + value5, rasterGlyphCacheEntry2.y()));
            }

            arrayList = arrayList2;
            value4 += value5;
         }

         return new RasterGlyphCache.RasterGlyphCacheEntry3(arrayList, value4);
      } else {
         return RasterGlyphCache.RasterGlyphCacheEntry3.EMPTY;
      }
   }

   Font fontFor(int count3) {
      return this.systemFontProvider.getComputeIfAbsent(count3);
   }

   public float measureCached(String text2) {
      return text2 != null && !text2.isEmpty() ? this.floatByKey.computeIfAbsent(text2, this::measure) : 0.0F;
   }

   float getRound2() {
      return this.round2;
   }

   private float measure(String text2) {
      float value2 = 0.0F;
      float value3 = 0.0F;
      int count3 = 0;

      while (count3 < text2.length()) {
         int codePointAt2 = text2.codePointAt(count3);
         if (codePointAt2 == 10) {
            count3 += Character.charCount(codePointAt2);
            value3 = Math.max(value3, value2);
            value2 = 0.0F;
         } else if (codePointAt2 == 9) {
            count3 += Character.charCount(codePointAt2);
            value2 += this.max2 * 4.0F;
         } else if (Character.isISOControl(codePointAt2)) {
            count3 += Character.charCount(codePointAt2);
         } else {
            Font font = this.fontFor(codePointAt2);
            int count4 = count3;
            count3 += Character.charCount(codePointAt2);

            while (true) {
               if (count3 < text2.length()) {
                  int codePointAt3 = text2.codePointAt(count3);
                  if (codePointAt3 != 10 && codePointAt3 != 9 && !Character.isISOControl(codePointAt3)) {
                     Font font2 = this.fontFor(codePointAt3);
                     if (SystemFontProvider.getPSName2(font).equals(SystemFontProvider.getPSName2(font2))) {
                        count3 += Character.charCount(codePointAt3);
                        continue;
                     }
                  }
               }

               value2 += this.measureWithFont(font, text2.substring(count4, count3));
               break;
            }
         }
      }

      return Math.max(value3, value2);
   }

   private RasterGlyph getGlyph(Font font, int count3, float value2) {
      RasterGlyphCache.RasterGlyphCacheEntry rasterGlyphCacheEntry = new RasterGlyphCache.RasterGlyphCacheEntry(SystemFontProvider.getPSName2(font), count3);
      return this.rasterGlyphByKey.computeIfAbsent(rasterGlyphCacheEntry, it -> this.rasterizeGlyph(font, count3, value2));
   }

   @Override
   public void close() {
      this.rasterGlyphByKey.clear();
      this.fontByKey.clear();
      this.rasterTextLayoutByKey.clear();
      this.floatByKey.clear();

      for (FontTexture fontTexture : this.fontTextures) {
         fontTexture.close();
      }

      this.fontTextures.clear();
   }

   float getRound3() {
      return this.round3;
   }

   private Font getComputeIfAbsent(Font font) {
      return this.fontByKey.computeIfAbsent(font, font2 -> font2.deriveFont(0, this.value * this.count));
   }

   private RasterGlyph rasterizeGlyph(Font font, int count3, float value2) {
      Font font2 = this.getComputeIfAbsent(font);
      GlyphVector glyphVector = font2.createGlyphVector(this.fontRenderContext, new int[]{count3});
      GlyphMetrics glyphMetrics = glyphVector.getGlyphMetrics(0);
      float value3 = Math.max(value2 > 0.0F ? value2 : glyphMetrics.getAdvance() / this.count, 0.0F);
      Rectangle pixelBounds = glyphVector.getPixelBounds(this.fontRenderContext, 0.0F, 0.0F);
      if (pixelBounds.width > 0 && pixelBounds.height > 0) {
         int count4 = pixelBounds.width + this.count2 * 2;
         int count5 = pixelBounds.height + this.count2 * 2;
         if (count4 > 0 && count5 > 0 && count4 <= 512 && count5 <= 512) {
            BufferedImage bufferedImage = new BufferedImage(count4, count5, 2);
            Graphics2D graphics2D = bufferedImage.createGraphics();
            graphics2D.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            graphics2D.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
            graphics2D.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            graphics2D.setRenderingHint(RenderingHints.KEY_ALPHA_INTERPOLATION, RenderingHints.VALUE_ALPHA_INTERPOLATION_QUALITY);
            graphics2D.setRenderingHint(RenderingHints.KEY_COLOR_RENDERING, RenderingHints.VALUE_COLOR_RENDER_QUALITY);
            graphics2D.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_NORMALIZE);
            graphics2D.setColor(Color.WHITE);
            graphics2D.drawGlyphVector(glyphVector, this.count2 - pixelBounds.x, this.count2 - pixelBounds.y);
            graphics2D.dispose();
            FontTexture.FontTextureEntry fontTextureEntry = this.allocate(count4, count5);
            if (fontTextureEntry == null) {
               return RasterGlyph.empty(value3);
            }

            fontTextureEntry.page().upload(bufferedImage, fontTextureEntry.x(), fontTextureEntry.y());
            float value4 = (float)(pixelBounds.x - this.count2) / this.count;
            float value5 = (float)(pixelBounds.y - this.count2) / this.count;
            float value6 = (float)count4 / this.count;
            float value7 = (float)count5 / this.count;
            return new RasterGlyph(
               fontTextureEntry.page(),
               fontTextureEntry.u0(),
               fontTextureEntry.v0(),
               fontTextureEntry.u1(),
               fontTextureEntry.v1(),
               value4,
               value5,
               value6,
               value7,
               value3
            );
         } else {
            return RasterGlyph.empty(value3);
         }
      } else {
         return RasterGlyph.empty(value3);
      }
   }

   public RasterTextLayout layoutCached(String text2) {
      return text2 != null && !text2.isEmpty() ? this.rasterTextLayoutByKey.computeIfAbsent(text2, this::buildLayout) : RasterTextLayout.rasterTextLayout;
   }

   RasterGlyph glyphFor(int count3) {
      if (count3 == 9) {
         RasterGlyph rasterGlyph = this.glyphFor(32);
         return rasterGlyph.withAdvance(rasterGlyph.advance() * 4.0F);
      } else {
         Font font = this.systemFontProvider.getComputeIfAbsent(count3);
         Font font2 = this.getComputeIfAbsent(font);
         GlyphVector glyphVector = font2.createGlyphVector(this.fontRenderContext, new String(Character.toChars(count3)));
         int currentGlyphCode = glyphVector.getGlyphCode(0);
         float glyphMetrics2 = glyphVector.getGlyphMetrics(0).getAdvance() / this.count;
         return this.getGlyph(font, currentGlyphCode, glyphMetrics2);
      }
   }

   public RasterGlyphCache(SystemFontProvider initialSystemFontProvider, float value2) {
      this.systemFontProvider = initialSystemFontProvider;
      this.value = value2;
      this.count = PixelSnap.max2(value2);
      this.count2 = PixelSnap.max3(this.count);
      this.fontRenderContext = new FontRenderContext(new AffineTransform(), RenderingHints.VALUE_TEXT_ANTIALIAS_ON, RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
      Font font = initialSystemFontProvider.getPrimary().deriveFont(0, value2 * this.count);
      LineMetrics lineMetrics = font.getLineMetrics("Mg", this.fontRenderContext);
      this.round2 = (float)Math.round(lineMetrics.getAscent()) / this.count;
      this.round3 = (float)Math.round(Math.max(value2 * this.count, lineMetrics.getHeight())) / this.count;
      this.max2 = Math.max(font.createGlyphVector(this.fontRenderContext, " ").getGlyphMetrics(0).getAdvance() / this.count, value2 * 0.25F);
   }

   private record RasterGlyphCacheEntry(String fontKey, int glyphCode) {
   }

   record RasterGlyphCacheEntry2(RasterGlyph glyph, float x, float y) {
   }

   record RasterGlyphCacheEntry3(List<RasterGlyphCache.RasterGlyphCacheEntry2> glyphs, float advance) {
      static final RasterGlyphCache.RasterGlyphCacheEntry3 EMPTY = new RasterGlyphCache.RasterGlyphCacheEntry3(List.of(), 0.0F);
   }
}
