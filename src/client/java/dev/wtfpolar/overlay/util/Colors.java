package dev.wtfpolar.overlay.util;

public final class Colors {
   public static final int count = -1;
   public static final int count2 = -16777216;
   public static final int count3 = -65536;
   public static final int count4 = -16711936;
   public static final int count5 = -16776961;

   private static int green(int count6) {
      return count6 >>> 8 & 0xFF;
   }

   public static int lerpArgb(int count6, int count7, float value) {
      float finite = Float.isFinite(value) ? Math.clamp(value, 0.0F, 1.0F) : 0.0F;
      int count8 = Math.round(
         alpha(opaqueIfNoAlpha(count6)) + (alpha(opaqueIfNoAlpha(count7)) - alpha(opaqueIfNoAlpha(count6))) * finite
      );
      int count9 = Math.round(red(count6) + (red(count7) - red(count6)) * finite);
      int count10 = Math.round(green(count6) + (green(count7) - green(count6)) * finite);
      int count11 = Math.round(blue(count6) + (blue(count7) - blue(count6)) * finite);
      return rgba(count9, count10, count11, count8);
   }

   private static int red(int count6) {
      return count6 >>> 16 & 0xFF;
   }

   public static int alpha(int count6) {
      return count6 >>> 24 & 0xFF;
   }

   public static int rgba(int count6, int count7, int count8, int count9) {
      return (count9 & 0xFF) << 24 | (count6 & 0xFF) << 16 | (count7 & 0xFF) << 8 | count8 & 0xFF;
   }

   private Colors() {
   }

   public static int scaleAlpha(int count6, float value) {
      if (!Float.isFinite(value)) {
         value = 1.0F;
      }

      return setAlpha(count6, Math.clamp(Math.round(alpha(opaqueIfNoAlpha(count6)) * value), 0, 255));
   }

   public static int setAlpha(int count6, int count7) {
      return count6 & 16777215 | (count7 & 0xFF) << 24;
   }

   private static int blue(int count6) {
      return count6 & 0xFF;
   }

   private static int opaqueIfNoAlpha(int count6) {
      return (count6 & 0xFF000000) == 0 && (count6 & 16777215) != 0 ? count6 | 0xFF000000 : count6;
   }

   public static int rgb(int count6, int count7, int count8) {
      return rgba(count6, count7, count8, 255);
   }
}
