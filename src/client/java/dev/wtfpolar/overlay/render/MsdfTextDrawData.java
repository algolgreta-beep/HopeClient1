package dev.wtfpolar.overlay.render;

public record MsdfTextDrawData(
   String fontName,
   String text,
   float x,
   float y,
   float size,
   int colorTopLeft,
   int colorTopRight,
   int colorBottomRight,
   int colorBottomLeft,
   float rotationDegrees,
   float rotationOriginX,
   float rotationOriginY,
   float fadeLeftX,
   float fadeRightX,
   float fadeWidth,
   float fadeLeftStrength,
   float fadeRightStrength
) {
   private static int alpha(int count) {
      return count >>> 24 & 0xFF;
   }

   private static float clamp01(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   public boolean hasHorizontalFade() {
      return (this.fadeLeftStrength > 0.001F || this.fadeRightStrength > 0.001F) && this.fadeWidth > 0.0F && this.fadeRightX > this.fadeLeftX;
   }

   public MsdfTextDrawData(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      int count2,
      int count3,
      int count4,
      float value4,
      float value5,
      float value6
   ) {
      this(
         text2,
         text3,
         value,
         value2,
         value3,
         count,
         count2,
         count3,
         count4,
         value4,
         value5,
         value6,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F
      );
   }

   public MsdfTextDrawData(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      float value4,
      float value5,
      float value6
   ) {
      this(
         text2,
         text3,
         value,
         value2,
         value3,
         count,
         count,
         count,
         count,
         value4,
         value5,
         value6,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F
      );
   }

   public MsdfTextDrawData(
      String text2,
      String text3,
      float value,
      float value2,
      float value3,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      this(
         text2,
         text3,
         value,
         value2,
         value3,
         count,
         count2,
         count3,
         count4,
         0.0F,
         value,
         value2,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F
      );
   }

   public MsdfTextDrawData withHorizontalFade(float value, float value2, float value3, float value4, float value5) {
      return new MsdfTextDrawData(
         this.fontName,
         this.text,
         this.x,
         this.y,
         this.size,
         this.colorTopLeft,
         this.colorTopRight,
         this.colorBottomRight,
         this.colorBottomLeft,
         this.rotationDegrees,
         this.rotationOriginX,
         this.rotationOriginY,
         value,
         value2,
         value3,
         clamp01(value4),
         clamp01(value5)
      );
   }

   public MsdfTextDrawData(String text2, String text3, float value, float value2, float value3, int count) {
      this(text2, text3, value, value2, value3, count, count, count, count);
   }

   public boolean visible() {
      return this.text != null && !this.text.isEmpty() && !(this.size <= 0.0F)
         ? alpha(this.colorTopLeft) > 0 || alpha(this.colorTopRight) > 0 || alpha(this.colorBottomRight) > 0 || alpha(this.colorBottomLeft) > 0
         : false;
   }
}
