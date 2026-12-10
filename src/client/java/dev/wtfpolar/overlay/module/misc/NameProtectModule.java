package dev.wtfpolar.overlay.module.misc;

import dev.wtfpolar.overlay.setting.NumericTextSetting;

public final class NameProtectModule {
   private static final NameProtectModule INSTANCE = new NameProtectModule();
   public final NumericTextSetting numericTextSetting = new NumericTextSetting("Ник", "", "", 16);

   private NameProtectModule() {
   }

   public static NameProtectModule getNameProtect() {
      return INSTANCE;
   }

   public String protect(String text) {
      return text;
   }

   public int tintColor(int index, int color) {
      return color;
   }
}
