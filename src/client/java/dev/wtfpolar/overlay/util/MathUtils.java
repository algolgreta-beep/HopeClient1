package dev.wtfpolar.overlay.util;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.concurrent.ThreadLocalRandom;

public final class MathUtils {
   private static float[] values;
   private static float[] values2;
   private static long currentTimeMillis2 = 0L;
   private static SecureRandom secureRandom = new SecureRandom();

   public static float lerp(float value, float value2, float value3) {
      return value + value3 * (value2 - value);
   }

   public static float clampUnit(float value) {
      return max3(0.0F, 1.0F, value);
   }

   public static int clampInt(int count, int count2, int count3) {
      return Math.max(count, Math.min(count2, count3));
   }

   public static float randomFloat(float value, float value2) {
      checkRange(value, value2);
      return value + ThreadLocalRandom.current().nextFloat() * (value2 - value);
   }

   public static double roundToStep(double amount, double amount2) {
      if (amount2 <= 0.0) {
         throw new IllegalArgumentException("Step size must be positive");
      }

      long time = Math.round(amount / amount2);
      return time * amount2;
   }

   public static double lerpD(double amount, double amount2, float value) {
      return amount2 + (amount - amount2) * value;
   }

   public static float snapToStep(float value, float value2) {
      if (value2 <= 0.0F) {
         throw new IllegalArgumentException("Step size must be positive");
      }

      int count = Math.round(value / value2);
      return count * value2;
   }

   public static float randomRange(float value, float value2) {
      checkRange(value, value2);
      return value >= value2 ? value : (float)ThreadLocalRandom.current().nextDouble(value, value2);
   }

   public static int lerpInt(int count, int count2, float value) {
      return count + (int)(value * (count2 - count));
   }

   public static float randomTriangular(float value, float value2) {
      float nextFloat2 = secureRandom.nextFloat();
      float nextFloat3 = secureRandom.nextFloat();
      return value + (value2 - value) * ((nextFloat2 + nextFloat3) / 2.0F);
   }

   public static double randomRangeD(double amount, double amount2) {
      checkRange(amount, amount2);
      return amount >= amount2 ? amount : ThreadLocalRandom.current().nextDouble(amount, amount2);
   }

   public static double lerpD2(double amount, double amount2, double amount3) {
      return amount + amount3 * (amount2 - amount);
   }

   public static float wrapDegrees(float value) {
      return max3(0.0F, 360.0F, value);
   }

   public static float roundToStep2(float value, float value2) {
      double amount = (double)Math.round(value / value2) * value2;
      BigDecimal bigDecimal = new BigDecimal(amount);
      bigDecimal = bigDecimal.setScale(3, RoundingMode.HALF_UP);
      return bigDecimal.floatValue();
   }

   public static float toFloat(double amount) {
      return (float)amount;
   }

   public static double abs2(double amount, double amount2) {
      return Math.abs(amount - amount2);
   }

   public static SecureRandom getSecureRandom() {
      return secureRandom;
   }

   public static float getNextFloat(float value, float value2) {
      return value + (value2 - value) * secureRandom.nextFloat();
   }

   public static float randomGaussian(float value, float value2) {
      double nextDouble2 = secureRandom.nextDouble();
      double nextDouble3 = secureRandom.nextDouble();
      double nextGaussian2 = secureRandom.nextGaussian() * 0.02F;
      double amount = Math.pow(nextDouble2, 1.0 + secureRandom.nextDouble() * 0.7);
      double log1p2 = (nextDouble3 * 0.8 + 0.1) * (Math.log1p(nextDouble2 * 3.0) * 0.5 + 0.5);
      return (float)(value + (value2 - value) * amount * log1p2 + nextGaussian2);
   }

   private static void checkRange(double amount, double amount2) {
      if (amount > amount2) {
         throw new IllegalArgumentException("Minimum value cannot be greater than maximum value.");
      }
   }

   public static double roundTo(double amount, int count) {
      double amount2 = Math.pow(10.0, count);
      return Math.round(amount * amount2) / amount2;
   }

   public static double clamp01(double amount) {
      return max2(0.0, 1.0, amount);
   }

   private MathUtils() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   public static long getNextLong(long time, long time2) {
      return secureRandom.nextLong(time, time2);
   }

   public static float randomUniform(float value, float value2) {
      checkRange(value, value2);
      return value + ThreadLocalRandom.current().nextFloat() * (value2 - value);
   }

   public static double max2(double amount, double amount2, double amount3) {
      return Math.max(amount, Math.min(amount2, amount3));
   }

   public static float randomMixed(float value, float value2) {
      switch (secureRandom.nextInt(4)) {
         case 0:
            return randomTriangular(value, value2);
         case 1:
            return randomGaussian(value, value2);
         case 2:
            return getRandom(value, value2);
         default:
            return getNextFloat(value, value2);
      }
   }

   public static float getRandom(float value, float value2) {
      return value + (value2 - value) * (float)Math.random();
   }

   public static float max3(float value, float value2, float value3) {
      return Math.max(value, Math.min(value2, value3));
   }

   public static float smoothRandom(float value, float value2, float value3) {
      if (values == null) {
         values = new float[]{(value + value2) / 2.0F};
         values2 = new float[]{randomFloat(value, value2)};
      }

      if (System.currentTimeMillis() - currentTimeMillis2 > 250.0 + Math.random() * 300.0) {
         values2[0] = randomFloat(value, value2);
         currentTimeMillis2 = System.currentTimeMillis();
      }

      values[0] = values[0] + (values2[0] - values[0]) * value3;
      return values[0];
   }

   public static float lerpF(float value, float value2, float value3) {
      return value2 + (value - value2) * value3;
   }

   public static double wrapDegreesD(double amount) {
      return max2(0.0, 360.0, amount);
   }

   public static double distance(double amount, double amount2, double amount3, double amount4, double amount5, double amount6) {
      double amount7 = amount4 - amount;
      double amount8 = amount5 - amount2;
      double amount9 = amount6 - amount3;
      return Math.sqrt(amount7 * amount7 + amount8 * amount8 + amount9 * amount9);
   }
}
