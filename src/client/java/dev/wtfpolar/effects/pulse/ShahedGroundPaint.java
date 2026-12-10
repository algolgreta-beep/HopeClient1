package dev.wtfpolar.effects.pulse;

import net.minecraft.util.math.Vec3d;

record ShahedGroundPaint(
   Vec3d position,
   double soot,
   double blanket,
   double soil,
   double inside,
   double rim,
   double shade,
   double wallScale,
   double charred,
   double clod,
   double clodLight,
   double scorchEmber,
   double craterEmber,
   double distanceSquared
) {
   static ShahedGroundPaint sample(Vec3d position, Vec3d light, double seed) {
      double x = position.x;
      double z = position.z;
      double distance = Math.hypot(x, z);
      double dx = x / Math.max(distance, 1.0E-4);
      double dz = z / Math.max(distance, 1.0E-4);
      double edge = distance / 2.8 + (fbm(x * 1.3, z * 1.3, seed * 7.0) - 0.5) * 0.6;
      double streak = ShahedPaint.noise2(Math.atan2(z, x) * 4.0, seed * 11.0) * (1.0 - ShahedTiming.smooth(0.6, 1.4, edge));
      double soot = Math.max(1.0 - ShahedTiming.smooth(0.5, 1.0, edge), streak * 0.5 * (1.0 - ShahedTiming.smooth(0.9, 1.4, edge)));
      double radius = 1.45 * (0.85 + 0.3 * fbm(dx * 1.8, dz * 1.8, seed * 13.0));
      double rr = distance / radius;
      double grain = fbm(x * 7.0, z * 7.0, seed * 3.0);
      double reach = 1.4 + 1.1 * fbm(dx * 3.0, dz * 3.0, seed * 21.0);
      double blanket = (1.0 - ShahedTiming.smooth(reach * 0.55, reach, rr))
         * ShahedTiming.smooth(0.35, 0.6, fbm(x * 3.5, z * 3.5, seed * 17.0) + 0.25 * (1.0 - rr / reach));
      double u = (rr - 1.05) / 0.22;
      double slope = (rr < 1.0 ? rr / radius : 0.0) - 2.0 * u / 0.22 * (0.13 * Math.exp(-u * u)) / radius;
      Vec3d normal = new Vec3d(-slope * dx, 1.0, -slope * dz).normalize();
      double shade = (0.45 * (0.55 + 0.45 * normal.y) + 0.8 * Math.max(0.0, normal.dotProduct(light)))
         / (0.45 + 0.8 * Math.max(0.0, light.y));
      double inside = 1.0 - ShahedTiming.smooth(0.95, 1.02, rr);
      double rim = (1.0 - ShahedTiming.smooth(1.0, 1.35, rr)) * (1.0 - inside);
      double charred = 1.0 - ShahedTiming.smooth(0.1, 0.8, rr + (grain - 0.5) * 0.4);
      double clod = 0.0;
      double clodLight = 0.0;
      double cell = 0.3;
      double gridX = Math.floor(x / cell);
      double gridZ = Math.floor(z / cell);
      double sunX = light.x + 1.0E-4;
      double sunZ = light.z + 1.0E-4;
      double sunLength = Math.hypot(sunX, sunZ);

      for (int j = -1; j <= 1; j++) {
         for (int i = -1; i <= 1; i++) {
            double idX = gridX + i;
            double idZ = gridZ + j;
            double cx = (idX + 0.2 + 0.6 * ShahedPaint.hash21(idX + 37.0 * seed, idZ + 37.0 * seed)) * cell;
            double cz = (idZ + 0.2 + 0.6 * ShahedPaint.hash21(idX * 1.7 + 11.0 * seed, idZ * 1.7 + 11.0 * seed)) * cell;
            double far = Math.hypot(cx, cz) / 1.45;
            double chance = ShahedTiming.smooth(0.9, 1.15, far) * (1.0 - ShahedTiming.smooth(1.5, 3.2, far)) * 0.7;
            if (!(ShahedPaint.hash21(idX * 2.3 + 5.0 * seed, idZ * 2.3 + 5.0 * seed) > chance)) {
               double size = ShahedPaint.mix(0.035, 0.085, ShahedPaint.hash21(idX * 3.1 + seed, idZ * 3.1 + seed))
                  * ShahedPaint.mix(1.0, 0.6, ShahedTiming.smooth(1.2, 3.0, far));
               double ox = (x - cx) / size;
               double oz = (z - cz) / size;
               double coverage = 1.0 - ShahedTiming.smooth(0.7, 1.0, Math.hypot(ox, oz));
               if (coverage > clod) {
                  clod = coverage;
                  clodLight = Math.clamp((ox * sunX + oz * sunZ) / sunLength, -1.0, 1.0);
               }
            }
         }
      }

      double scorchEmber = ShahedTiming.smooth(0.74, 0.86, ShahedPaint.noise2(x * 5.5 + seed * 13.0, z * 5.5 + seed * 13.0))
         * (1.0 - ShahedTiming.smooth(0.15, 0.7, edge))
         * (1.0 - 0.8 * inside);
      double craterEmber = ShahedTiming.smooth(0.8, 0.9, ShahedPaint.noise2(x * 9.0 + seed * 5.0, z * 9.0 + seed * 5.0)) * charred * inside * 0.6;
      return new ShahedGroundPaint(
         position,
         soot,
         blanket,
         0.75 + 0.5 * grain,
         inside,
         rim,
         shade,
         ShahedPaint.mix(0.5, 1.0, ShahedTiming.smooth(0.0, 0.95, rr)),
         charred,
         clod,
         clodLight,
         scorchEmber,
         craterEmber,
         distance * distance
      );
   }

   int color(ShahedGroundPaint.Frame frame, double ambient) {
      ShahedTiming.GroundState time = frame.time;
      double clods = this.clod * time.debris() * time.crater();
      double rimAlpha = this.rim * time.crater() * 0.8;
      double insideAlpha = this.inside * time.crater() * 0.75;
      double blanketAlpha = this.blanket * time.debris() * time.crater() * 0.85;
      double rimWeight = rimAlpha * (1.0 - clods);
      double wallWeight = insideAlpha * (1.0 - rimAlpha) * (1.0 - clods);
      double blanketWeight = blanketAlpha * (1.0 - insideAlpha) * (1.0 - rimAlpha) * (1.0 - clods);
      double sootWeight = this.soot * time.scorch() * 0.72 * (1.0 - blanketAlpha) * (1.0 - insideAlpha) * (1.0 - rimAlpha) * (1.0 - clods);
      double soilWeight = this.soil
         * (
            clods * 0.8 * (0.75 + 0.45 * this.clodLight)
               + rimWeight * this.shade
               + blanketWeight * 0.9
               + wallWeight * this.shade * this.wallScale * 0.62 * (1.0 - this.charred)
         )
         * ambient;
      double charWeight = wallWeight * this.shade * this.wallScale * this.charred * ambient;
      double ember = (this.scorchEmber * frame.scorchHeat + this.craterEmber * frame.craterHeat)
         * time.crater()
         * (0.7 + 0.3 * ShahedPaint.noise2(frame.tau * 7.0, this.position.x * 3.0 + this.position.z * 2.0))
         * 1.6;
      double pool = Math.exp(-this.distanceSquared / frame.glowWidth) * time.glow() * 0.55;
      double layerAlpha = clods + rimWeight + wallWeight + blanketWeight + sootWeight;
      double alpha = layerAlpha + (1.0 - layerAlpha) * Math.clamp(ember + pool, 0.0, 1.0);
      if (alpha <= 0.0) {
         return 0;
      }

      int rgb = ShahedVisual.rgb(
         (0.36 * soilWeight + 0.03 * charWeight + 0.025 * sootWeight + ember + pool) / alpha,
         (0.27 * soilWeight + 0.027 * charWeight + 0.021 * sootWeight + 0.36 * ember + 0.52 * pool) / alpha,
         (0.19 * soilWeight + 0.025 * charWeight + 0.018 * sootWeight + 0.08 * ember + 0.2 * pool) / alpha
      );
      return ShahedVisual.channel(alpha) << 24 | rgb;
   }

   private static double fbm(double x, double z, double seedOffset) {
      x += seedOffset;
      z += seedOffset;
      double result = 0.0;

      for (double weight = 0.5; weight >= 0.0625; weight *= 0.5) {
         result += weight * ShahedPaint.noise2(x, z);
         x = x * 2.03 + 17.1;
         z = z * 2.03 + 17.1;
      }

      return result / 0.9375;
   }

   record Frame(double tau, ShahedTiming.GroundState time, double scorchHeat, double craterHeat, double glowWidth) {
      Frame(double tau) {
         this(
            tau,
            ShahedTiming.ground(tau),
            (0.25 + 0.75 * Math.exp(-tau / 1.3)) * Math.exp(-tau / 6.0),
            (0.3 + 0.7 * Math.exp(-tau / 1.2)) * Math.exp(-tau / 5.0),
            7.0 + 7.0 * Math.exp(-tau / 0.08)
         );
      }
   }
}
