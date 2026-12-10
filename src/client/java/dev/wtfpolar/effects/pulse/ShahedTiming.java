package dev.wtfpolar.effects.pulse;

final class ShahedTiming {
   static final double IMPACT = 1.9;
   static final double FIRE_END = 4.2;
   static final double END = 10.9;
   static final double AFTERMATH = 9.0;
   static final long IMPACT_NANOS = 1900000000L;
   static final long END_NANOS = 10900000000L;
   static final double SCORCH_RADIUS = 2.8;
   static final double CRATER_RADIUS = 1.45;
   private static final double PROP_SPEED = 150.0;
   private static final double PROP_BRAKE = 1.8;

   private ShahedTiming() {
   }

   static double smooth(double low, double high, double value) {
      double t = Math.clamp((value - low) / (high - low), 0.0, 1.0);
      return t * t * (3.0 - 2.0 * t);
   }

   static double appear(double seconds) {
      return smooth(0.0, 0.35, seconds);
   }

   static double propAngle(double seconds) {
      return seconds <= 1.9 ? 150.0 * seconds : 285.0 - 150.0 * Math.expm1(-1.8 * (seconds - 1.9)) / 1.8;
   }

   static double propBlur(double seconds) {
      double rate = 150.0 * Math.exp(-1.8 * Math.max(0.0, seconds - 1.9));
      return Math.min(Math.PI, rate * 1.5 / 60.0);
   }

   static double smokeFade(double tau) {
      return 1.0 - smooth(7.8, 9.0, tau);
   }

   static ShahedTiming.GroundState ground(double tau) {
      double fade = 1.0 - smooth(7.8, 9.0, tau);
      double glow = 0.9 * Math.exp(-tau / 0.07) + 0.3 * Math.exp(-tau / 0.6) + 0.08 * (1.0 - smooth(1.0, 9.0, tau));
      return new ShahedTiming.GroundState(smooth(0.0, 0.12, tau) * fade, smooth(0.0, 0.08, tau) * fade, smooth(0.25, 1.1, tau), glow);
   }

   record GroundState(double scorch, double crater, double debris, double glow) {
   }
}
