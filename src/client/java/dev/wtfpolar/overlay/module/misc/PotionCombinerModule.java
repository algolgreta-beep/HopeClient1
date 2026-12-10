package dev.wtfpolar.overlay.module.misc;

public final class PotionCombinerModule {
   private static final PotionCombinerModule INSTANCE = new PotionCombinerModule();

   private PotionCombinerModule() {
   }

   public static PotionCombinerModule getInstance() {
      return INSTANCE;
   }

   public boolean isEnabled() {
      return false;
   }
}
