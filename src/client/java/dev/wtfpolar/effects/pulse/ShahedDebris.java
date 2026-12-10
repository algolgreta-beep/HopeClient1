package dev.wtfpolar.effects.pulse;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.math.Vec3d;

final class ShahedDebris {
   private static final int STEPS_PER_SECOND = 100;
   private static final double STEP = 0.01;
   private static final double CLEARANCE = 0.002;

   private ShahedDebris() {
   }

   static ShahedDebris.Track simulate(
      ShahedDebris.Terrain terrain, Vec3d start, Vec3d velocity, Vec3d axis, double spin, double gravity, double seconds, List<Vec3d> probes
   ) {
      int steps = (int)Math.ceil(seconds * 100.0);
      List<ShahedDebris.Pose> samples = new ArrayList<>(steps + 1);
      Vec3d center = start;
      double angle = 0.0;
      double vx = velocity.x;
      double vy = velocity.y;
      double vz = velocity.z;
      double[] previousY = new double[probes.size()];

      for (int p = 0; p < probes.size(); p++) {
         previousY[p] = start.y + probes.get(p).y;
      }

      ShahedDebris.Contact firstContact = null;
      boolean settled = false;
      samples.add(new ShahedDebris.Pose(start, 0.0));

      for (int i = 1; i <= steps; i++) {
         vy -= gravity * 0.01;
         angle += spin * 0.01;
         center = center.add(vx * 0.01, vy * 0.01, vz * 0.01);
         ShahedDebris.Rotation rotation = new ShahedDebris.Rotation(axis, angle);
         double lift = 0.0;
         Vec3d contact = null;

         for (int p = 0; p < probes.size(); p++) {
            Vec3d point = center.add(rotation.apply(probes.get(p)));
            double floor = terrain.floor(point.x, point.z, previousY[p] + 0.018, point.y - 0.002);
            double correction = floor + 0.002 - point.y;
            if (correction > lift) {
               lift = correction;
               contact = new Vec3d(point.x, floor, point.z);
            }

            previousY[p] = point.y;
         }

         if (contact != null) {
            double down = Math.max(0.0, -vy);
            if (firstContact == null) {
               firstContact = new ShahedDebris.Contact(i * 0.01, contact, down);
            }

            center = center.add(0.0, lift, 0.0);

            for (int p = 0; p < previousY.length; p++) {
               previousY[p] += lift;
            }

            double drag = vy > 0.0 ? 0.9 : (down > 0.9 ? 0.54 : 0.79);
            vx *= drag;
            vz *= drag;
            spin *= drag;
            if (vy <= 0.0) {
               vy = down > 0.9 ? Math.min(1.65, down * 0.31) : 0.0;
            }

            settled = vy == 0.0 && vx * vx + vz * vz < 0.023 && Math.abs(spin) < 0.21;
         }

         samples.add(new ShahedDebris.Pose(center, angle));
         if (settled) {
            break;
         }
      }

      return new ShahedDebris.Track(List.copyOf(samples), settled, firstContact);
   }

   record Contact(double time, Vec3d point, double speed) {
   }

   record Pose(Vec3d center, double angle) {
   }

   static final class Rotation {
      private final Vec3d axis;
      private final double sin;
      private final double cos;

      Rotation(Vec3d axis, double angle) {
         this.axis = axis;
         this.sin = Math.sin(angle);
         this.cos = Math.cos(angle);
      }

      Vec3d apply(Vec3d point) {
         return point.multiply(this.cos)
            .add(this.axis.crossProduct(point).multiply(this.sin))
            .add(this.axis.multiply(this.axis.dotProduct(point) * (1.0 - this.cos)));
      }
   }

   interface Terrain {
      double floor(double var1, double var3, double var5, double var7);
   }

   record Track(List<ShahedDebris.Pose> samples, boolean settled, ShahedDebris.Contact firstContact) {
      ShahedDebris.Pose at(double seconds) {
         if (seconds < 0.0) {
            return null;
         } else {
            double index = seconds * 100.0;
            int last = this.samples.size() - 1;
            if (!(index >= last)) {
               int i = (int)index;
               ShahedDebris.Pose a = this.samples.get(i);
               ShahedDebris.Pose b = this.samples.get(i + 1);
               double t = index - i;
               return new ShahedDebris.Pose(a.center.lerp(b.center, t), a.angle + (b.angle - a.angle) * t);
            } else {
               return !this.settled && !(index <= last + 1) ? null : this.samples.get(last);
            }
         }
      }
   }
}
