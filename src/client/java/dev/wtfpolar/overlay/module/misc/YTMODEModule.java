package dev.wtfpolar.overlay.module.misc;

public final class YTMODEModule {
   private static final YTMODEModule INSTANCE = new YTMODEModule();

   private YTMODEModule() {
   }

   public static YTMODEModule getInstance() {
      return INSTANCE;
   }

   public boolean isEnabled() {
      return false;
   }
}
