package dev.wtfpolar.module.impl.combat.aura.spookytime;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.util.concurrent.ThreadLocalRandom;

public final class SpookyTimeMath implements dev.wtfpolar.utils.annotation.IMinecraft {
   private static float[] smoothedRandomValue;
   private static float[] randomTargetValue;
   private static long lastRandomTargetAt = 0L;
   private static SecureRandom secureRandom = new SecureRandom();

   public static float lerp(float start, float end, float factor) {
      return start + factor * (end - start);
   }

   public static float clampUnit(float value) {
      return clampFloat(0.0F, 1.0F, value);
   }

   public static int clampInt(int min, int max, int value) {
      return Math.max(min, Math.min(max, value));
   }

   public static float randomFloat(float min, float max) {
      validateRange(min, max);
      return min + ThreadLocalRandom.current().nextFloat() * (max - min);
   }

   public static double roundToStep(double value, double step) {
      if (step <= 0.0) {
         throw new IllegalArgumentException("Step size must be positive");
      }

      long steps = Math.round(value / step);
      return steps * step;
   }

   public static double interpolateTowardFirst(double target, double start, float factor) {
      return start + (target - start) * factor;
   }

   public static float roundToStep(float value, float step) {
      if (step <= 0.0F) {
         throw new IllegalArgumentException("Step size must be positive");
      }

      int steps = Math.round(value / step);
      return steps * step;
   }

   public static float randomFloatFromDouble(float min, float max) {
      validateRange(min, max);
      return min >= max ? min : (float)ThreadLocalRandom.current().nextDouble(min, max);
   }

   public static int lerpInt(int start, int end, float factor) {
      return start + (int)(factor * (end - start));
   }

   public static float triangularRandomFloat(float min, float max) {
      float firstSample = secureRandom.nextFloat();
      float secondSample = secureRandom.nextFloat();
      return min + (max - min) * ((firstSample + secondSample) / 2.0F);
   }

   public static double randomDouble(double min, double max) {
      validateRange(min, max);
      return min >= max ? min : ThreadLocalRandom.current().nextDouble(min, max);
   }

   public static double lerp(double start, double end, double factor) {
      return start + factor * (end - start);
   }

   public static float clampDegrees(float angle) {
      return clampFloat(0.0F, 360.0F, angle);
   }

   public static float roundStepToMillis(float value, float step) {
      double rounded = (double)Math.round(value / step) * step;
      BigDecimal bigDecimal = new BigDecimal(rounded);
      bigDecimal = bigDecimal.setScale(3, RoundingMode.HALF_UP);
      return bigDecimal.floatValue();
   }

   public static float toFloat(double value) {
      return (float)value;
   }

   public static double absoluteDifference(double first, double second) {
      return Math.abs(first - second);
   }

   public static SecureRandom getSecureRandom() {
      return secureRandom;
   }

   public static float secureRandomFloat(float min, float max) {
      return min + (max - min) * secureRandom.nextFloat();
   }

   public static float skewedRandomFloat(float min, float max) {
      double firstSample = secureRandom.nextDouble();
      double secondSample = secureRandom.nextDouble();
      double noise = secureRandom.nextGaussian() * 0.02F;
      double skew = Math.pow(firstSample, 1.0 + secureRandom.nextDouble() * 0.7);
      double scale = (secondSample * 0.8 + 0.1) * (Math.log1p(firstSample * 3.0) * 0.5 + 0.5);
      return (float)(min + (max - min) * skew * scale + noise);
   }

   private static void validateRange(double min, double max) {
      if (min > max) {
         throw new IllegalArgumentException("Minimum value cannot be greater than maximum value.");
      }
   }

   public static double roundDecimals(double value, int decimals) {
      double scale = Math.pow(10.0, decimals);
      return Math.round(value * scale) / scale;
   }

   public static double clampUnit(double value) {
      return clampDouble(0.0, 1.0, value);
   }

   private SpookyTimeMath() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   public static long randomLong(long min, long max) {
      return secureRandom.nextLong(min, max);
   }

   public static float uniformRandomFloat(float min, float max) {
      validateRange(min, max);
      return min + ThreadLocalRandom.current().nextFloat() * (max - min);
   }

   public static double clampDouble(double min, double max, double value) {
      return Math.max(min, Math.min(max, value));
   }

   public static float mixedRandomFloat(float min, float max) {
      switch (secureRandom.nextInt(4)) {
         case 0:
            return triangularRandomFloat(min, max);
         case 1:
            return skewedRandomFloat(min, max);
         case 2:
            return mathRandomFloat(min, max);
         default:
            return secureRandomFloat(min, max);
      }
   }

   public static float mathRandomFloat(float min, float max) {
      return min + (max - min) * (float)Math.random();
   }

   public static float clampFloat(float min, float max, float value) {
      return Math.max(min, Math.min(max, value));
   }

   public static float smoothRandomFloat(float min, float max, float smoothing) {
      if (smoothedRandomValue == null) {
         smoothedRandomValue = new float[]{(min + max) / 2.0F};
         randomTargetValue = new float[]{randomFloat(min, max)};
      }

      if (System.currentTimeMillis() - lastRandomTargetAt > 250.0 + Math.random() * 300.0) {
         randomTargetValue[0] = randomFloat(min, max);
         lastRandomTargetAt = System.currentTimeMillis();
      }

      smoothedRandomValue[0] = smoothedRandomValue[0] + (randomTargetValue[0] - smoothedRandomValue[0]) * smoothing;
      return smoothedRandomValue[0];
   }

   public static float interpolateTowardFirst(float target, float start, float factor) {
      return start + (target - start) * factor;
   }

   public static double clampDegrees(double angle) {
      return clampDouble(0.0, 360.0, angle);
   }

   public static double distance3D(double x1, double y1, double z1, double x2, double y2, double z2) {
      double dx = x2 - x1;
      double dy = y2 - y1;
      double dz = z2 - z1;
      return Math.sqrt(dx * dx + dy * dy + dz * dz);
   }
 public static float mouseSensitivityStep(){double s=mc.options.getMouseSensitivity().getValue();return (float)(Math.pow(s*0.6F+0.2F,3)*8*0.15);}
 public static float quantizeMouseDelta(float x){float step=mouseSensitivityStep();return Math.round(x/step)*step;}
}
