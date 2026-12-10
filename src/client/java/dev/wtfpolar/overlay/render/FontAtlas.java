package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.MsdfGlyph;

import java.util.Arrays;
import java.util.Map;
import net.minecraft.util.Identifier;

public final class FontAtlas {
   private static final MsdfGlyph msdfGlyph2 = MsdfGlyph.nonDrawable(0.0F);
   private final Identifier identifier2;
   private final int count;
   private final int count2;
   private final float value;
   private final float value2;
   private final float value3;
   private final float value4;
   private final Map<Integer, MsdfGlyph> msdfGlyphByKey;
   private final Map<Long, Float> floatByKey;
   private final MsdfGlyph msdfGlyph3;

   public float[] glyphBounds(String text, float value5) {
      if (text != null && !text.isEmpty()) {
         float value6 = this.value3 * value5;
         float value7 = Float.MAX_VALUE;
         float value8 = -Float.MAX_VALUE;
         float value9 = Float.MAX_VALUE;
         float value10 = -Float.MAX_VALUE;
         boolean flag = false;
         float value11 = 0.0F;
         int count3 = -1;
         int count4 = 0;

         while (count4 < text.length()) {
            int codePointAt2 = text.codePointAt(count4);
            count4 += Character.charCount(codePointAt2);
            if (codePointAt2 == 10) {
               count3 = -1;
            } else {
               MsdfGlyph msdfGlyph = this.getGlyph(codePointAt2);
               if (count3 != -1) {
                  value11 += this.kerning(count3, codePointAt2) * value5;
               }

               if (!this.isContainsKey(codePointAt2) && SmallTextAtlasBaker.isWhitespace2(codePointAt2)) {
                  value7 = Math.min(value7, value11);
                  value8 = Math.max(value8, value11 + SmallTextAtlasBaker.getComputeIfAbsent(codePointAt2) * value5);
                  value9 = Math.min(value9, value6 - 0.74F * value5);
                  value10 = Math.max(value10, value6);
                  flag = true;
               } else if (msdfGlyph.drawable()) {
                  value7 = Math.min(value7, value11 + msdfGlyph.planeLeft() * value5);
                  value8 = Math.max(value8, value11 + msdfGlyph.planeRight() * value5);
                  value9 = Math.min(value9, value6 - msdfGlyph.planeTop() * value5);
                  value10 = Math.max(value10, value6 - msdfGlyph.planeBottom() * value5);
                  flag = true;
               }

               value11 += (
                     !this.isContainsKey(codePointAt2) && SmallTextAtlasBaker.isWhitespace2(codePointAt2)
                        ? SmallTextAtlasBaker.getComputeIfAbsent(codePointAt2)
                        : msdfGlyph.advance()
                  )
                  * value5;
               count3 = codePointAt2;
            }
         }

         return flag ? new float[]{value7, value9, value8, value10} : new float[]{0.0F, 0.0F, 0.0F, 0.0F};
      } else {
         return new float[]{0.0F, 0.0F, 0.0F, 0.0F};
      }
   }

   public int getCount() {
      return this.count;
   }

   public int getCount2() {
      return this.count2;
   }

   float kerning(int count3, int count4) {
      if (this.floatByKey.isEmpty()) {
         return 0.0F;
      }

      Float floatValue = this.floatByKey.get((long)count3 << 32 | count4 & 4294967295L);
      return floatValue == null ? 0.0F : floatValue;
   }

   public float ascent(float value5) {
      return this.value2 * value5;
   }

   public float descent(float value5) {
      return this.value4 * value5;
   }

   public float lineHeight(float value5) {
      return this.value3 * value5;
   }

   public boolean isContainsKey(int count3) {
      return this.msdfGlyphByKey.containsKey(count3);
   }

   public float[] layoutGlyphs(String text, float value5) {
      if (text != null && !text.isEmpty()) {
         float[] floatArray = new float[text.length() * 8];
         float value6 = 0.0F;
         float value7 = this.lineHeight(value5);
         int count3 = 0;
         int count4 = -1;
         int count5 = 0;

         while (count5 < text.length()) {
            int codePointAt2 = text.codePointAt(count5);
            count5 += Character.charCount(codePointAt2);
            MsdfGlyph msdfGlyph = this.getGlyph(codePointAt2);
            if (count4 != -1) {
               value6 += this.kerning(count4, codePointAt2) * value5;
            }

            if (msdfGlyph.drawable()) {
               floatArray[count3] = value6 + msdfGlyph.planeLeft() * value5;
               floatArray[count3 + 1] = value7 - msdfGlyph.planeTop() * value5;
               floatArray[count3 + 2] = value6 + msdfGlyph.planeRight() * value5;
               floatArray[count3 + 3] = value7 - msdfGlyph.planeBottom() * value5;
               floatArray[count3 + 4] = msdfGlyph.u0();
               floatArray[count3 + 5] = msdfGlyph.v0();
               floatArray[count3 + 6] = msdfGlyph.u1();
               floatArray[count3 + 7] = msdfGlyph.v1();
               count3 += 8;
            }

            value6 += msdfGlyph.advance() * value5;
            count4 = codePointAt2;
         }

         return Arrays.copyOf(floatArray, count3);
      } else {
         return new float[0];
      }
   }

   public float measure(String text, float value5) {
      if (text != null && !text.isEmpty()) {
         float value6 = 0.0F;
         float value7 = 0.0F;
         int count3 = -1;
         int count4 = 0;

         while (count4 < text.length()) {
            int codePointAt2 = text.codePointAt(count4);
            count4 += Character.charCount(codePointAt2);
            if (codePointAt2 == 10) {
               value6 = Math.max(value6, value7);
               value7 = 0.0F;
               count3 = -1;
            } else {
               MsdfGlyph msdfGlyph = this.getGlyph(codePointAt2);
               if (count3 != -1) {
                  value7 += this.kerning(count3, codePointAt2) * value5;
               }

               value7 += (
                     !this.isContainsKey(codePointAt2) && SmallTextAtlasBaker.isWhitespace2(codePointAt2)
                        ? SmallTextAtlasBaker.getComputeIfAbsent(codePointAt2)
                        : msdfGlyph.advance()
                  )
                  * value5;
               count3 = codePointAt2;
            }
         }

         return Math.max(value6, value7);
      } else {
         return 0.0F;
      }
   }

   MsdfGlyph getGlyph(int count3) {
      MsdfGlyph msdfGlyph = this.msdfGlyphByKey.get(count3);
      if (msdfGlyph != null) {
         return msdfGlyph;
      } else {
         return count3 > 32 && !Character.isWhitespace(count3) && Character.isDefined(count3) ? this.msdfGlyph3 : msdfGlyph2;
      }
   }

   public FontAtlas(
      Identifier identifier,
      int count3,
      int count4,
      float value5,
      float value6,
      float value7,
      float value8,
      Map<Integer, MsdfGlyph> msdfGlyph4,
      Map<Long, Float> floatValue
   ) {
      this.identifier2 = identifier;
      this.count = count3;
      this.count2 = count4;
      this.value = value5;
      this.value2 = value6;
      this.value3 = value7;
      this.value4 = value8;
      this.msdfGlyphByKey = msdfGlyph4;
      this.floatByKey = floatValue;
      MsdfGlyph msdfGlyph = msdfGlyph4.get(63);
      this.msdfGlyph3 = msdfGlyph != null ? msdfGlyph : msdfGlyph2;
   }

   public Identifier getIdentifier2() {
      return this.identifier2;
   }

   public float getValue() {
      return this.value;
   }
}
