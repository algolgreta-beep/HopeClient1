package dev.wtfpolar.overlay;


public final class RotationSpeed {
   private final float value;
   private final float value2;
   private final float value3;
   private final float value4;

   public float getValue3() {
      return this.value3;
   }

   public float getValue() {
      return this.value;
   }

   public RotationSpeed(float value5, float value6, float value7, float value8) {
      this.value = value5;
      this.value2 = value6;
      this.value3 = value7;
      this.value4 = value8;
   }

   public float getValue4() {
      return this.value4;
   }

   public float getValue2() {
      return this.value2;
   }

   public RotationSpeed(float value5, float value6) {
      this(value5, value6, value5, value6);
   }
}
