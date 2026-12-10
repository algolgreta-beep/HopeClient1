package dev.wtfpolar.overlay.render;

public final class GuiEffectsState {
   private static float max2 = 24.0F;
   private static float max3 = 1.0F;
   private static boolean flag;
   private static boolean flag2;

   public static void setFlag(boolean flag3) {
      flag = flag3;
   }

   public static boolean isFlag2() {
      return flag2;
   }

   public static void setBlurRadius(float value) {
      max2 = Math.max(0.0F, value);
   }

   public static void setFlag2(boolean flag3) {
      flag2 = flag3;
   }

   public static float getMax3() {
      return max3;
   }

   private GuiEffectsState() {
   }

   public static boolean isFlag() {
      return flag;
   }

   public static float getMax2() {
      return max2;
   }

   public static void setOpacity(float value) {
      max3 = Math.max(0.0F, Math.min(1.0F, value));
   }
}
