package dev.wtfpolar.overlay.render;

public record RippleDrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   float smoothness,
   float centerX,
   float centerY,
   float rippleRadius,
   float rippleSmoothness,
   int sourceColor,
   int targetColor,
   boolean isTextured
) {
   public RippleDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
      int count,
      int count2
   ) {
      this(
         value,
         value2,
         value3,
         value4,
         value5,
         value5,
         value5,
         value5,
         value6,
         value7,
         value8,
         value9,
         value10,
         count,
         count2,
         false
      );
   }

   public boolean visible() {
      return this.width > 0.0F && this.height > 0.0F;
   }
}
