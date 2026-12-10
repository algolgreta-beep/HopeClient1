package dev.wtfpolar.overlay.render;

public record LineDrawData(float x1, float y1, float x2, float y2, float thickness, int color, float fadeStart, float fadeEnd) {
   public float[] corners() {
      float value = this.x2 - this.x1;
      float value2 = this.y2 - this.y1;
      float value3 = (float)Math.sqrt(value * value + value2 * value2);
      if (value3 < 1.0E-4F) {
         value3 = 1.0E-4F;
      }

      float value4 = -value2 / value3 * this.thickness * 0.5F;
      float value5 = value / value3 * this.thickness * 0.5F;
      return new float[]{
         this.x1 + value4,
         this.y1 + value5,
         this.x1 - value4,
         this.y1 - value5,
         this.x2 - value4,
         this.y2 - value5,
         this.x2 + value4,
         this.y2 + value5
      };
   }

   public float length() {
      float value = this.x2 - this.x1;
      float value2 = this.y2 - this.y1;
      return (float)Math.sqrt(value * value + value2 * value2);
   }

   public LineDrawData(float value, float value2, float value3, float value4, float value5, int count) {
      this(value, value2, value3, value4, value5, count, 1.0F, 1.0F);
   }

   public boolean visible() {
      if (!(this.thickness <= 0.0F) && (this.color >>> 24 & 0xFF) != 0) {
         float value = this.x2 - this.x1;
         float value2 = this.y2 - this.y1;
         return value * value + value2 * value2 > 1.0E-4F;
      } else {
         return false;
      }
   }
}
