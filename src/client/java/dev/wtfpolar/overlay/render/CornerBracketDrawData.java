package dev.wtfpolar.overlay.render;

public record CornerBracketDrawData(float x, float y, float size, float radius, float stroke, float smoothness, int quadrant, int color) {
   public static final float DEFAULT_SMOOTHNESS = 0.25F;
   public static final int TL = 0;
   public static final int TR = 1;
   public static final int BR = 2;
   public static final int BL = 3;

   public CornerBracketDrawData(float value, float value2, float value3, float value4, float value5, int count, int count2) {
      this(value, value2, value3, value4, value5, 0.25F, count, count2);
   }

   public boolean visible() {
      return this.size > 0.0F && this.stroke > 0.0F && this.color >>> 24 != 0;
   }
}
