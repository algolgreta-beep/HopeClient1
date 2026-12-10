package dev.wtfpolar.effects.pulse;

import java.util.Random;
import net.minecraft.util.math.Vec3d;

final class ShahedEmbers {
   private final Vec3d hit;
   private final ShahedDebris.Terrain ground;
   private final Random random;
   private final Vec3d drift;
   private int lastStep = -1;

   ShahedEmbers(Vec3d hit, ShahedDebris.Terrain ground, double phase) {
      this.hit = hit;
      this.ground = ground;
      this.random = new Random(Double.doubleToLongBits(phase));
      this.drift = new Vec3d(Math.cos(phase + 1.8) * 0.006, 0.0, Math.sin(phase + 1.8) * 0.006);
   }

   void tick(double tau, ShahedEmbers.Sink output) {
      if (!(tau < 0.0) && !(tau >= 1.8)) {
         int step = (int)Math.floor(tau * 20.0 + 1.0E-6);
         if (step > this.lastStep) {
            boolean first = this.lastStep < 0;
            this.lastStep = step;
            if (first && tau < 0.2) {
               for (int i = 0; i < 4; i++) {
                  Vec3d radial = this.radial();
                  output.emit(
                     this.hit.add(radial.multiply(this.random.nextDouble() * 0.32)),
                     radial.multiply(0.025 + this.random.nextDouble() * 0.035).add(0.0, 0.06, 0.0)
                  );
               }
            }

            if (this.ground != null && tau >= 0.35 && step % 6 == 0) {
               Vec3d spread = this.radial().multiply(Math.sqrt(this.random.nextDouble()) * 2.8);
               double y = this.ground.floor(spread.x, spread.z, 1.1, -1.5);
               if (Double.isFinite(y)) {
                  output.emit(spread.add(0.0, y + 0.1, 0.0), this.drift.add(0.0, 0.015 + this.random.nextDouble() * 0.022, 0.0));
               }
            }
         }
      }
   }

   private Vec3d radial() {
      double angle = this.random.nextDouble() * (Math.PI * 2);
      return new Vec3d(Math.cos(angle), 0.0, Math.sin(angle));
   }

   @FunctionalInterface
   interface Sink {
      void emit(Vec3d var1, Vec3d var2);
   }
}
