package dev.wtfpolar.overlay.render;

public record MsdfGlyph(
   boolean drawable,
   float advance,
   float planeLeft,
   float planeTop,
   float planeRight,
   float planeBottom,
   float u0,
   float v0,
   float u1,
   float v1
) {
   public static MsdfGlyph nonDrawable(float value) {
      return new MsdfGlyph(false, value, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
   }
}
