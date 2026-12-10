package dev.wtfpolar.overlay.render;

public record TexturedQuadDrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTL,
   float radiusTR,
   float radiusBR,
   float radiusBL,
   float smoothness,
   int colorTopLeft,
   int colorTopRight,
   int colorBottomRight,
   int colorBottomLeft,
   float u0,
   float v0,
   float u1,
   float v1,
   float rotationDegrees,
   float rotationOriginX,
   float rotationOriginY
) {
   public TexturedQuadDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      int count2,
      int count3,
      int count4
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
         0.0F,
         count,
         count2,
         count3,
         count4,
         0.0F,
         0.0F,
         1.0F,
         1.0F,
         0.0F,
         0.0F,
         0.0F
      );
   }
}
