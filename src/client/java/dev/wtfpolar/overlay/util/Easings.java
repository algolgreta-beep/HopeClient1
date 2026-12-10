package dev.wtfpolar.overlay.util;


public final class Easings {
   public static final double BACK_C1 = 1.70158;
   public static final double BACK_C2 = 2.5949095;
   public static final double BACK_C3 = 2.70158;
   public static final double ELASTIC_C4 = Math.PI * 2.0 / 3.0;
   public static final double ELASTIC_C5 = Math.PI * 4.0 / 9.0;
   public static final EasingFunction LINEAR = value -> value;
   public static final EasingFunction EASE_IN_QUAD = easeInIntegerPower(2);
   public static final EasingFunction EASE_OUT_QUAD = easeOutIntegerPower(2);
   public static final EasingFunction EASE_IN_OUT_QUAD = easeInOutPower(2.0);
   public static final EasingFunction EASE_IN_CUBIC = easeInIntegerPower(3);
   public static final EasingFunction EASE_OUT_CUBIC = easeOutIntegerPower(3);
   public static final EasingFunction EASE_IN_OUT_CUBIC = easeInOutPower(3.0);
   public static final EasingFunction EASE_IN_QUART = easeInIntegerPower(4);
   public static final EasingFunction EASE_OUT_QUART = easeOutIntegerPower(4);
   public static final EasingFunction EASE_IN_OUT_QUART = easeInOutPower(4.0);
   public static final EasingFunction EASE_IN_QUINT = easeInIntegerPower(5);
   public static final EasingFunction EASE_OUT_QUINT = easeOutIntegerPower(5);
   public static final EasingFunction EASE_IN_OUT_QUINT = easeInOutPower(5.0);
   public static final EasingFunction EASE_IN_SINE = it -> 1.0 - Math.cos(it * Math.PI / 2.0);
   public static final EasingFunction EASE_OUT_SINE = it -> Math.sin(it * Math.PI / 2.0);
   public static final EasingFunction EASE_IN_OUT_SINE = it -> -(Math.cos(Math.PI * it) - 1.0) / 2.0;
   public static final EasingFunction EASE_IN_CIRC = it -> 1.0 - Math.sqrt(1.0 - Math.pow(it, 2.0));
   public static final EasingFunction EASE_OUT_CIRC = it -> Math.sqrt(1.0 - Math.pow(it - 1.0, 2.0));
   public static final EasingFunction EASE_IN_OUT_CIRC = value -> value < 0.5
      ? (1.0 - Math.sqrt(1.0 - Math.pow(2.0 * value, 2.0))) / 2.0
      : (Math.sqrt(1.0 - Math.pow(-2.0 * value + 2.0, 2.0)) + 1.0) / 2.0;
   public static final EasingFunction EASE_IN_ELASTIC = value -> value != 0.0 && value != 1.0
      ? Math.pow(-2.0, 10.0 * value - 10.0) * Math.sin((value * 10.0 - 10.75) * (Math.PI * 2.0 / 3.0))
      : value;
   public static final EasingFunction EASE_OUT_ELASTIC = value -> value != 0.0 && value != 1.0
      ? Math.pow(2.0, -10.0 * value) * Math.sin((value * 10.0 - 0.75) * (Math.PI * 2.0 / 3.0)) + 1.0
      : value;
   public static final EasingFunction EASE_IN_OUT_ELASTIC = it -> {
      if (it != 0.0 && it != 1.0) {
         return it < 0.5
            ? -(Math.pow(2.0, 20.0 * it - 10.0) * Math.sin((20.0 * it - 11.125) * (Math.PI * 4.0 / 9.0))) / 2.0
            : Math.pow(2.0, -20.0 * it + 10.0) * Math.sin((20.0 * it - 11.125) * (Math.PI * 4.0 / 9.0)) / 2.0 + 1.0;
      } else {
         return it;
      }
   };
   public static final EasingFunction EASE_IN_EXPO = value -> value != 0.0 ? Math.pow(2.0, 10.0 * value - 10.0) : value;
   public static final EasingFunction EASE_OUT_EXPO = value -> value != 1.0 ? 1.0 - Math.pow(2.0, -10.0 * value) : value;
   public static final EasingFunction EASE_IN_OUT_EXPO = it -> {
      if (it != 0.0 && it != 1.0) {
         return it < 0.5 ? Math.pow(2.0, 20.0 * it - 10.0) / 2.0 : (2.0 - Math.pow(2.0, -20.0 * it + 10.0)) / 2.0;
      } else {
         return it;
      }
   };
   public static final EasingFunction EASE_IN_BACK = it -> 2.70158 * Math.pow(it, 3.0) - 1.70158 * Math.pow(it, 2.0);
   public static final EasingFunction EASE_OUT_BACK = it -> 1.0
      + 2.70158 * Math.pow(it - 1.0, 3.0)
      + 1.70158 * Math.pow(it - 1.0, 2.0);
   public static final EasingFunction EASE_IN_OUT_BACK = value -> value < 0.5
      ? Math.pow(2.0 * value, 2.0) * (7.189819 * value - 2.5949095) / 2.0
      : (Math.pow(2.0 * value - 2.0, 2.0) * (3.5949095 * (value * 2.0 - 2.0) + 2.5949095) + 2.0) / 2.0;
   public static final EasingFunction EASE_OUT_BOUNCE = it -> {
      double amount = 7.5625;
      double amount2 = 2.75;
      if (it < 1.0 / amount2) {
         return amount * Math.pow(it, 2.0);
      } else if (it < 2.0 / amount2) {
         return amount * Math.pow(it - 1.5 / amount2, 2.0) + 0.75;
      } else {
         return it < 2.5 / amount2
            ? amount * Math.pow(it - 2.25 / amount2, 2.0) + 0.9375
            : amount * Math.pow(it - 2.625 / amount2, 2.0) + 0.984375;
      }
   };
   public static final EasingFunction EASE_IN_BOUNCE = it -> 1.0 - EASE_OUT_BOUNCE.apply(1.0 - it);
   public static final EasingFunction EASE_IN_OUT_BOUNCE = value -> value < 0.5
      ? (1.0 - EASE_OUT_BOUNCE.apply(1.0 - 2.0 * value)) / 2.0
      : (1.0 + EASE_OUT_BOUNCE.apply(2.0 * value - 1.0)) / 2.0;

   public static EasingFunction easeOutPower(double amount) {
      return it -> 1.0 - Math.pow(1.0 - it, amount);
   }

   public static EasingFunction easeInIntegerPower(int count) {
      return easeInPower(count);
   }

   public static EasingFunction easeOutIntegerPower(int count) {
      return easeOutPower(count);
   }

   public static EasingFunction easeInPower(double amount) {
      return it -> Math.pow(it, amount);
   }

   private Easings() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }

   public static EasingFunction easeInOutPower(double amount) {
      return it -> it < 0.5
         ? Math.pow(2.0, amount - 1.0) * Math.pow(it, amount)
         : 1.0 - Math.pow(-2.0 * it + 2.0, amount) / 2.0;
   }
}
