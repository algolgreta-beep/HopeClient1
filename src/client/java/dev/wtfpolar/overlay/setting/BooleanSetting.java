package dev.wtfpolar.overlay.setting;

public final class BooleanSetting extends Setting<BooleanSetting> {
   private boolean value;
   private final boolean defaultValue;

   public BooleanSetting setValue(boolean newValue) {
      if (newValue != this.value) {
         this.value = newValue;
         this.notifyChanged();
      }

      return this;
   }

   public boolean getDefaultValue() {
      return this.defaultValue;
   }

   public boolean getValue() {
      return this.value;
   }

   public BooleanSetting(String name, String text) {
      this(name, text, false);
   }

   public boolean isChecked() {
      return this.value;
   }

   public BooleanSetting(String name, String text, boolean initialValue) {
      super(name, text);
      this.value = initialValue;
      this.defaultValue = initialValue;
   }

   public BooleanSetting toggleValue() {
      return this.setValue(!this.value);
   }
}
