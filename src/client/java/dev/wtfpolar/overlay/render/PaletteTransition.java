package dev.wtfpolar.overlay.render;

public final class PaletteTransition {
   private static long startedAtMillis = -4611686018427387904L;

   private PaletteTransition() {
   }

   public static float getProgress() {
      float currentTimeMillis2 = (float)(System.currentTimeMillis() - startedAtMillis) / 700.0F;
      return !(currentTimeMillis2 < 0.0F) && !(currentTimeMillis2 > 1.0F) ? currentTimeMillis2 : -1.0F;
   }

   public static void start() {
      startedAtMillis = System.currentTimeMillis();
   }
}
