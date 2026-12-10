package dev.wtfpolar.overlay.module.combat;

public final class MaceHelperModule {
   private static final MaceHelperModule INSTANCE = new MaceHelperModule();

   private MaceHelperModule() {
   }

   public static MaceHelperModule getInstance() {
      return INSTANCE;
   }

   public boolean isActive() {
      return false;
   }
}
