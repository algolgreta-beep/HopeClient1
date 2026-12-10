package dev.wtfpolar.overlay.util;

import dev.wtfpolar.overlay.MinecraftAccess;

public final class MouseSensitivity implements MinecraftAccess {
   public static float gcd() {
      return (float)(sensitivityFactor() * 0.15);
   }

   public static float snapToGrid(float value2) {
      return value2 / step() * step();
   }

   public static float applyGcd(float value2) {
      return round3(value2) * gcd();
   }

   public float getPow() {
      return (float)(Math.pow(mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2, 3.0) * 8.0 * 0.15);
   }

   public static float getAbs(float value2) {
      return round3(value2) == 0.0F && Math.abs(value2) >= gcd() * 0.2F
         ? Math.signum(value2) * gcd()
         : applyGcd(value2);
   }

   public static float round2(float value2) {
      return Math.round(value2 / step()) * step();
   }

   public static float round3(float value2) {
      return Math.round(value2 / gcd());
   }

   public static float getPow2() {
      return (float)(Math.pow(mc.options.getMouseSensitivity().getValue() * 0.6 + 0.2, 3.0) * 0.78);
   }

   public static float step() {
      return getPow2() * 0.15F;
   }

   public float round4(float value2) {
      return Math.round(value2 / this.getPow()) * this.getPow();
   }

   public static float sensitivityFactor() {
      double value = mc.options.getMouseSensitivity().getValue();
      return (float)(Math.pow(value * 0.6F + 0.2F, 3.0) * 8.0);
   }
}
