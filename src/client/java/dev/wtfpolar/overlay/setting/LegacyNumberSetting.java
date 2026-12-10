package dev.wtfpolar.overlay.setting;

public final class LegacyNumberSetting extends NumberSetting {
   public LegacyNumberSetting(String name, String text, double amount, double minimum, double maximum, double amount2) {
      super(name, text, (float)amount, (float)minimum, (float)maximum, (float)amount2, false);
   }
}
