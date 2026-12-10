package dev.wtfpolar.overlay.setting;

import dev.wtfpolar.overlay.setting.TextSetting;

public final class NumericTextSetting extends TextSetting {
   private boolean flag;

   public NumericTextSetting integerOnly() {
      this.flag = true;
      return this;
   }

   public NumericTextSetting(String name, String text, String text2, int count) {
      super(name, text, text2, count);
   }

   @Override
   public void insertText(String text) {
      super.insertText(text != null && this.flag ? text.replaceAll("\\D", "") : text);
   }
}
