package dev.wtfpolar.overlay.setting;

import java.util.function.Supplier;

public class NumberSetting extends Setting<NumberSetting> {
   private float value;
   private float minimum = 0.0F;
   private float maximum = 1.0F;
   private float step = 0.01F;
   private boolean integral;
   private String suffix = "";
   private Supplier<Boolean> automatic = () -> Boolean.FALSE;

   public NumberSetting withStep(float newStep) {
      if (newStep > 0.0F) {
         this.step = newStep;
         this.value = this.clampAndSnap(this.value);
      }

      return this;
   }

   public NumberSetting withSuffix(String text) {
      this.suffix = text == null ? "" : text;
      return this;
   }

   public double doubleValue() {
      return this.value;
   }

   public float getStep() {
      return this.step;
   }

   public float getFraction() {
      return this.maximum <= this.minimum ? 0.0F : (this.value - this.minimum) / (this.maximum - this.minimum);
   }

   public void setFraction(float value2) {
      float value3 = Math.max(0.0F, Math.min(1.0F, value2));
      this.setValue(this.minimum + (this.maximum - this.minimum) * value3);
   }

   private int decimalPlaces() {
      return !this.integral && !(this.step >= 1.0F) ? Math.max(1, (int)Math.ceil(-Math.log10(this.step))) : 0;
   }

   public int intValue() {
      return Math.round(this.value);
   }

   public String getSuffix() {
      return this.suffix;
   }

   public NumberSetting withIntegerStep(int newStep) {
      return this.withStep(newStep);
   }

   public float getMinimum() {
      return this.minimum;
   }

   public float getMaximum() {
      return this.maximum;
   }

   public NumberSetting(String name, String text) {
      super(name, text);
      this.value = 0.0F;
   }

   public NumberSetting automaticWhen(Supplier<Boolean> newAutomatic) {
      if (newAutomatic != null) {
         this.automatic = newAutomatic;
      }

      return this;
   }

   public boolean isAutomatic() {
      return Boolean.TRUE.equals(this.automatic.get());
   }

   public boolean isIntegral() {
      return this.integral;
   }

   public NumberSetting withIntegerRange(int newMinimum, int newMaximum) {
      this.minimum = newMinimum;
      this.maximum = newMaximum;
      this.integral = true;
      this.step = 1.0F;
      this.value = this.clampAndSnap(this.value);
      return this;
   }

   public NumberSetting withRange(float newMinimum, float newMaximum) {
      this.minimum = newMinimum;
      this.maximum = newMaximum;
      this.integral = false;
      this.value = this.clampAndSnap(this.value);
      return this;
   }

   private float clampAndSnap(float value2) {
      float value3 = Math.max(this.minimum, Math.min(this.maximum, value2));
      if (this.step > 0.0F) {
         value3 = this.minimum + Math.round((value3 - this.minimum) / this.step) * this.step;
         value3 = Math.max(this.minimum, Math.min(this.maximum, value3));
      }

      return this.integral ? Math.round(value3) : value3;
   }

   public float floatValue() {
      return this.value;
   }

   public String getDisplayValue() {
      int decimalPlaces2 = this.decimalPlaces();
      String toString2 = decimalPlaces2 <= 0 ? Integer.toString(Math.round(this.value)) : String.format("%." + decimalPlaces2 + "f", this.value);
      return this.suffix.isEmpty() ? toString2 : toString2 + this.suffix;
   }

   protected NumberSetting(
      String name, String text, float value2, float initialMinimum, float initialMaximum, float value3, boolean initialIntegral
   ) {
      super(name, text);
      this.minimum = initialMinimum;
      this.maximum = initialMaximum;
      this.step = value3 <= 0.0F ? (initialIntegral ? 1.0F : 0.01F) : value3;
      this.integral = initialIntegral;
      this.value = this.clampAndSnap(value2);
   }

   public NumberSetting setValue(float value2) {
      float currentValue = this.clampAndSnap(value2);
      if (currentValue != this.value) {
         this.value = currentValue;
         this.notifyChanged();
      }

      return this;
   }

   public float getValue() {
      return this.value;
   }
}
