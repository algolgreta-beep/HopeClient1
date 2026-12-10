package dev.wtfpolar.effects.pulse;

import net.minecraft.util.math.Vec3d;

final class ShahedFlight {
   static final double NOSE_OFFSET = 1.72;
   private static final int SEGMENTS = 256;
   private static final Vec3d UP = new Vec3d(0.0, 1.0, 0.0);
   private static final long FRAME_STEP_NANOS = 30000000L;
   private final Vec3d start;
   private final Vec3d climb;
   private final Vec3d dive;
   private final Vec3d end;
   private final Vec3d impact;
   private final Vec3d impactForward;
   private final double[] distances = new double[257];

   ShahedFlight(Vec3d cameraOffset, float targetHeight, boolean approachesFromLeft) {
      Vec3d flat = new Vec3d(cameraOffset.x, 0.0, cameraOffset.z);
      Vec3d towardCamera = flat.lengthSquared() < 1.0E-4 ? new Vec3d(0.0, 0.0, 1.0) : flat.normalize();
      Vec3d away = towardCamera.multiply(-1.0);
      Vec3d across = new Vec3d(-towardCamera.z, 0.0, towardCamera.x).multiply(approachesFromLeft ? 1.0 : -1.0);
      this.impact = new Vec3d(0.0, Math.max(0.5F, targetHeight * 0.55F), 0.0);
      this.start = away.multiply(34.0).add(across.multiply(-6.0)).add(0.0, 16.0, 0.0);
      this.climb = away.multiply(14.0).add(across.multiply(16.0)).add(0.0, 15.0, 0.0);
      Vec3d diveHeading = new Vec3d(this.climb.x, 0.0, this.climb.z).normalize();
      this.dive = this.impact.add(diveHeading.multiply(6.5)).add(0.0, 9.5, 0.0);
      this.impactForward = this.impact.subtract(this.dive).normalize();
      this.end = this.impact.subtract(this.impactForward.multiply(1.72));
      Vec3d previous = this.start;

      for (int i = 1; i <= 256; i++) {
         Vec3d next = this.position(i / 256.0);
         this.distances[i] = this.distances[i - 1] + previous.distanceTo(next);
         previous = next;
      }
   }

   Vec3d impactPoint() {
      return this.impact;
   }

   Vec3d approachStart() {
      return this.start;
   }

   Vec3d retreatDirection() {
      return new Vec3d(this.impactForward.x, 0.0, this.impactForward.z).normalize();
   }

   private Vec3d sample(long elapsedNanos) {
      double time = Math.clamp(elapsedNanos / 1.9E9, 0.0, 1.0);
      double distance = this.distances[256] * (0.55 * time + 0.45 * time * time);
      int low = 0;
      int high = 256;

      while (high - low > 1) {
         int mid = low + high >>> 1;
         if (this.distances[mid] <= distance) {
            low = mid;
         } else {
            high = mid;
         }
      }

      double span = this.distances[high] - this.distances[low];
      double t = (low + (span > 1.0E-6 ? (distance - this.distances[low]) / span : 0.0)) / 256.0;
      return this.position(t);
   }

   private Vec3d position(double t) {
      double u = 1.0 - t;
      return this.start
         .multiply(u * u * u)
         .add(this.climb.multiply(3.0 * u * u * t))
         .add(this.dive.multiply(3.0 * u * t * t))
         .add(this.end.multiply(t * t * t));
   }

   ShahedFlight.Frame frame(long elapsedNanos, double phase) {
      long time = Math.clamp(elapsedNanos, 0L, 1900000000L);
      Vec3d current = this.sample(time);
      Vec3d previous = this.sample(time - 30000000L);
      Vec3d next = this.sample(time + 30000000L);
      Vec3d tangent = next.subtract(previous);
      Vec3d forward = tangent.lengthSquared() < 1.0E-8 ? this.impactForward : tangent.normalize();
      Vec3d side = forward.crossProduct(UP);
      side = side.lengthSquared() < 1.0E-6 ? new Vec3d(0.0, 0.0, 1.0) : side.normalize();
      Vec3d up = side.crossProduct(forward).normalize();
      Vec3d acceleration = previous.add(next).subtract(current.multiply(2.0)).multiply(1111.111111111111);
      double t = time * 1.0E-9;
      double bank = Math.clamp(0.75 * Math.atan2(acceleration.dotProduct(side), 9.8), -0.8, 0.8)
         + 0.05 * Math.sin(6.1 * t + phase)
         + 0.025 * Math.sin(14.3 * t + 2.0 * phase);
      Vec3d rolledUp = up.multiply(Math.cos(bank)).add(side.multiply(Math.sin(bank)));
      Vec3d rolledSide = forward.crossProduct(rolledUp).normalize();
      double pitch = 0.02 * Math.sin(9.7 * t + 3.0 * phase);
      Vec3d pitchedForward = forward.multiply(Math.cos(pitch)).add(rolledUp.multiply(Math.sin(pitch))).normalize();
      Vec3d pitchedUp = rolledSide.crossProduct(pitchedForward).normalize();
      return new ShahedFlight.Frame(current, pitchedForward, pitchedUp, rolledSide);
   }

   record Frame(Vec3d position, Vec3d forward, Vec3d up, Vec3d side) {
      Vec3d rotate(Vec3d point) {
         return this.forward
            .multiply(point.x)
            .add(this.up.multiply(point.y))
            .add(this.side.multiply(point.z));
      }
   }
}
