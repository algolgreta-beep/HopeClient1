package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.util.GuiScale;

public final class PixelSnap {
   static final int count = 512;
   static final int count2 = 2;
   static final int count3 = 1024;

   static int max2(float value) {
      return Math.max(1, Math.round(GuiScale.baseScale()));
   }

   static float getRound(float value, float value2) {
      return value2 > 1.0E-4F ? Math.round(value * value2) / value2 : snap(value);
   }

   static int max3(int count4) {
      return Math.max(4, count4 + 2);
   }

   public static float snap(float value) {
      float value2 = GuiScale.baseScale();
      return Math.round(value * value2) / value2;
   }

   private PixelSnap() {
   }
}
