package dev.wtfpolar.overlay.render;

public record ImageDrawData(
   String texture,
   float x,
   float y,
   float size,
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
   float rotationOriginY,
   float explicitWidth,
   float explicitHeight,
   boolean nearest,
   boolean glow
) {
   public static final int DEFAULT_COLOR = -1;
   public static final float DEFAULT_SMOOTHNESS = 0.0F;

   public boolean visible() {
      return this.texture != null
         && !this.texture.isBlank()
         && (this.size > 0.0F || this.explicitWidth > 0.0F && this.explicitHeight > 0.0F)
         && (
            effectiveAlpha(this.colorTopLeft) > 0
               || effectiveAlpha(this.colorTopRight) > 0
               || effectiveAlpha(this.colorBottomRight) > 0
               || effectiveAlpha(this.colorBottomLeft) > 0
         );
   }

   public ImageDrawData withColors(int... intArray) {
      if (intArray != null && intArray.length != 0) {
         if (intArray.length == 1) {
            return this.withColors(intArray[0], intArray[0], intArray[0], intArray[0]);
         } else if (intArray.length == 2) {
            return this.withColors(intArray[0], intArray[1], intArray[1], intArray[0]);
         } else {
            return intArray.length == 3
               ? this.withColors(intArray[0], intArray[1], intArray[2], intArray[0])
               : this.withColors(intArray[0], intArray[1], intArray[2], intArray[3]);
         }
      } else {
         return this;
      }
   }

   public ImageDrawData withUv(float value, float value2, float value3, float value4) {
      return new ImageDrawData(
         this.texture,
         this.x,
         this.y,
         this.size,
         this.radiusTL,
         this.radiusTR,
         this.radiusBR,
         this.radiusBL,
         this.smoothness,
         this.colorTopLeft,
         this.colorTopRight,
         this.colorBottomRight,
         this.colorBottomLeft,
         value,
         value2,
         value3,
         value4,
         this.rotationDegrees,
         this.rotationOriginX,
         this.rotationOriginY,
         this.explicitWidth,
         this.explicitHeight,
         this.nearest,
         this.glow
      );
   }

   private ImageDrawData withColors(int count, int count2, int count3, int count4) {
      return new ImageDrawData(
         this.texture,
         this.x,
         this.y,
         this.size,
         this.radiusTL,
         this.radiusTR,
         this.radiusBR,
         this.radiusBL,
         this.smoothness,
         count,
         count2,
         count3,
         count4,
         this.u0,
         this.v0,
         this.u1,
         this.v1,
         this.rotationDegrees,
         this.rotationOriginX,
         this.rotationOriginY,
         this.explicitWidth,
         this.explicitHeight,
         this.nearest,
         this.glow
      );
   }

   public ImageDrawData(String text, float value, float value2, float value3, float value4, int count) {
      this(
         text,
         value,
         value2,
         value3,
         value4,
         value4,
         value4,
         value4,
         0.0F,
         count,
         count,
         count,
         count,
         0.0F,
         0.0F,
         1.0F,
         1.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         false,
         false
      );
   }

   public ImageDrawData(
      String text,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      this(
         text,
         value,
         value2,
         value3,
         value4,
         value5,
         value6,
         value7,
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
         0.0F,
         0.0F,
         0.0F,
         false,
         false
      );
   }

   private static int effectiveAlpha(int count) {
      return count >>> 24 & 0xFF;
   }

   public ImageDrawData(
      String text,
      float value,
      float value2,
      float value3,
      float value4,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      this(
         text,
         value,
         value2,
         value3,
         value4,
         value4,
         value4,
         value4,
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
         0.0F,
         0.0F,
         0.0F,
         false,
         false
      );
   }

   public ImageDrawData withRotation(float value, float value2, float value3) {
      return new ImageDrawData(
         this.texture,
         this.x,
         this.y,
         this.size,
         this.radiusTL,
         this.radiusTR,
         this.radiusBR,
         this.radiusBL,
         this.smoothness,
         this.colorTopLeft,
         this.colorTopRight,
         this.colorBottomRight,
         this.colorBottomLeft,
         this.u0,
         this.v0,
         this.u1,
         this.v1,
         value,
         value2,
         value3,
         this.explicitWidth,
         this.explicitHeight,
         this.nearest,
         this.glow
      );
   }

   public ImageDrawData(String text, float value, float value2, float value3, float value4) {
      this(
         text,
         value,
         value2,
         value3,
         value4,
         value4,
         value4,
         value4,
         0.0F,
         -1,
         -1,
         -1,
         -1,
         0.0F,
         0.0F,
         1.0F,
         1.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         false,
         false
      );
   }

   public ImageDrawData withGlow() {
      return this.glow
         ? this
         : new ImageDrawData(
            this.texture,
            this.x,
            this.y,
            this.size,
            this.radiusTL,
            this.radiusTR,
            this.radiusBR,
            this.radiusBL,
            this.smoothness,
            this.colorTopLeft,
            this.colorTopRight,
            this.colorBottomRight,
            this.colorBottomLeft,
            this.u0,
            this.v0,
            this.u1,
            this.v1,
            this.rotationDegrees,
            this.rotationOriginX,
            this.rotationOriginY,
            this.explicitWidth,
            this.explicitHeight,
            this.nearest,
            true
         );
   }

   public ImageDrawData withSmoothness(float value) {
      return new ImageDrawData(
         this.texture,
         this.x,
         this.y,
         this.size,
         this.radiusTL,
         this.radiusTR,
         this.radiusBR,
         this.radiusBL,
         value,
         this.colorTopLeft,
         this.colorTopRight,
         this.colorBottomRight,
         this.colorBottomLeft,
         this.u0,
         this.v0,
         this.u1,
         this.v1,
         this.rotationDegrees,
         this.rotationOriginX,
         this.rotationOriginY,
         this.explicitWidth,
         this.explicitHeight,
         this.nearest,
         this.glow
      );
   }

   public float radius() {
      return this.radiusTL;
   }

   public ImageDrawData(String text, float value, float value2, float value3, float value4, float value5, int count) {
      this(
         text,
         value,
         value2,
         0.0F,
         value5,
         value5,
         value5,
         value5,
         0.0F,
         count,
         count,
         count,
         count,
         0.0F,
         0.0F,
         1.0F,
         1.0F,
         0.0F,
         0.0F,
         0.0F,
         Math.max(0.0F, value3),
         Math.max(0.0F, value4),
         false,
         false
      );
   }

   public ImageDrawData withNearest() {
      return this.nearest
         ? this
         : new ImageDrawData(
            this.texture,
            this.x,
            this.y,
            this.size,
            this.radiusTL,
            this.radiusTR,
            this.radiusBR,
            this.radiusBL,
            this.smoothness,
            this.colorTopLeft,
            this.colorTopRight,
            this.colorBottomRight,
            this.colorBottomLeft,
            this.u0,
            this.v0,
            this.u1,
            this.v1,
            this.rotationDegrees,
            this.rotationOriginX,
            this.rotationOriginY,
            this.explicitWidth,
            this.explicitHeight,
            true,
            this.glow
         );
   }
}
