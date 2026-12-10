package dev.wtfpolar.overlay.render;

public record ArcColorSpan(float startDegrees, float endDegrees, int color) {
   public static ArcColorSpan of(float value, float value2, int count) {
      return new ArcColorSpan(value, value2, count);
   }
}
