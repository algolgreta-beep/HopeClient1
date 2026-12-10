package dev.wtfpolar.overlay.setting;

import dev.wtfpolar.overlay.setting.Setting;

import java.awt.Color;

public final class ColorSetting extends Setting<ColorSetting> {
   private int argb;

   private float[] getHsb() {
      Color color = new Color(this.argb, true);
      return Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
   }

   public int getArgb() {
      return this.argb;
   }

   public int getOpaqueRgb() {
      return 0xFF000000 | this.argb & 16777215;
   }

   public float getSaturation() {
      return this.getHsb()[1];
   }

   public ColorSetting withHsb(float value, float value2, float value3) {
      int alpha = this.getAlpha();
      int hSBtoRGB = Color.HSBtoRGB(value, value2, value3) & 16777215;
      return this.setValue(alpha << 24 | hSBtoRGB);
   }

   public float getBrightness() {
      return this.getHsb()[2];
   }

   public ColorSetting(String name, String text, Color color) {
      super(name, text);
      this.argb = color.getRGB();
   }

   public ColorSetting(String name, String text) {
      this(name, text, new Color(255, 255, 255, 255));
   }

   public ColorSetting withArgb(int newArgb) {
      return this.setValue(newArgb);
   }

   public int getValue() {
      return this.argb;
   }

   public ColorSetting withAlpha(float value) {
      int count = Math.round(Math.max(0.0F, Math.min(1.0F, value)) * 255.0F);
      return this.setValue(count << 24 | this.argb & 16777215);
   }

   public int getAlpha() {
      return this.argb >> 24 & 0xFF;
   }

   public ColorSetting setValue(int newArgb) {
      if (newArgb != this.argb) {
         this.argb = newArgb;
         this.notifyChanged();
      }

      return this;
   }

   public float getHue() {
      return this.getHsb()[0];
   }
}
