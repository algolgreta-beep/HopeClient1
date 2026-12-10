package dev.wtfpolar.overlay.render;

public record RasterTextDrawData(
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
   boolean fadeLeft,
   boolean fadeRight,
   float fadeLeftX,
   float fadeRightX,
   float fadeWidth,
   float fadeLeftStrength,
   float fadeRightStrength,
   boolean snapOrigin
) {
   public boolean visible() {
      return this.text != null
         && !this.text.isEmpty()
         && this.size > 0.0F
         && ((this.colorTopLeft | this.colorTopRight | this.colorBottomRight | this.colorBottomLeft) >>> 24 & 0xFF) > 0;
   }

   public RasterTextDrawData withHorizontalFade(float value, float value2, float value3, float value4, float value5) {
      return new RasterTextDrawData(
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
         value4 > 0.001F,
         value5 > 0.001F,
         value,
         value2,
         value3,
         clamp01(value4),
         clamp01(value5),
         this.snapOrigin
      );
   }

   public RasterTextDrawData withoutPixelSnap() {
      return new RasterTextDrawData(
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
         this.fadeLeft,
         this.fadeRight,
         this.fadeLeftX,
         this.fadeRightX,
         this.fadeWidth,
         this.fadeLeftStrength,
         this.fadeRightStrength,
         false
      );
   }

   public RasterTextDrawData withHorizontalFade(float value, float value2, float value3, boolean flag, boolean flag2) {
      return this.withHorizontalFade(value, value2, value3, flag ? 1.0F : 0.0F, flag2 ? 1.0F : 0.0F);
   }

   public RasterTextDrawData(String text2, String text3, float value, float value2, float value3, int count) {
      this(text2, text3, value, value2, value3, count, count, count, count);
   }

   public RasterTextDrawData(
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
         false,
         false,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         true
      );
   }

   public boolean hasHorizontalFade() {
      return (this.fadeLeftStrength > 0.001F || this.fadeRightStrength > 0.001F) && this.fadeWidth > 0.0F && this.fadeRightX > this.fadeLeftX;
   }

   private static float clamp01(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }
}
