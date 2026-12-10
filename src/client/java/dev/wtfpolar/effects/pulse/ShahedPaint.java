package dev.wtfpolar.effects.pulse;

import net.minecraft.util.math.Vec3d;

record ShahedPaint(double dust, double seams, double soot) {
   static ShahedPaint sample(Vec3d center, Vec3d a, Vec3d b, Vec3d c, Vec3d d, int material, int piece) {
      double dust = 0.9 + 0.2 * noise3(center.x * 5.0 + 3.0, center.y * 5.0 + 3.0, center.z * 5.0 + 3.0);
      double minX = Math.min(Math.min(a.x, b.x), Math.min(c.x, d.x));
      double maxX = Math.max(Math.max(a.x, b.x), Math.max(c.x, d.x));
      double minZ = Math.min(Math.min(a.z, b.z), Math.min(c.z, d.z));
      double maxZ = Math.max(Math.max(a.z, b.z), Math.max(c.z, d.z));
      double lines = 0.0;
      if (material <= 1 || material >= 4) {
         lines = Math.max(
            Math.max(band(minX, maxX, 1.27, 0.004), band(minX, maxX, 0.55, 0.003)), Math.max(band(minX, maxX, -0.35, 0.003), band(minX, maxX, -1.1, 0.004))
         );
         if (center.y > 0.12) {
            if (Math.abs(center.z) < 0.1) {
               lines = Math.max(lines, Math.max(band(minX, maxX, -0.02, 0.003), band(minX, maxX, 0.42, 0.003)));
            }

            if (Math.abs(center.x - 0.2) < 0.22) {
               lines = Math.max(lines, Math.max(band(minZ, maxZ, -0.1, 0.003), band(minZ, maxZ, 0.1, 0.003)));
            }
         }
      } else if (material == 2) {
         double az = Math.abs(center.z);
         double low = Math.min(Math.abs(minZ), Math.abs(maxZ));
         double high = Math.max(Math.abs(minZ), Math.abs(maxZ));
         lines = band(low, high, 0.32, 0.003) * 0.6;
         if (az > 0.42 && az < 1.13) {
            lines = Math.max(lines, band(minX, maxX, -1.27, 0.003));
         }

         if (center.x < -1.27) {
            lines = Math.max(lines, Math.max(band(low, high, 0.42, 0.003), band(low, high, 1.13, 0.003)));
         }
      }

      double shift = piece * 1.7;
      double soot = piece == 0
         ? 0.0
         : ShahedTiming.smooth(0.35, 0.75, fbm3(center.x * 7.0 + shift, center.y * 7.0 + shift, center.z * 7.0 + shift));
      return new ShahedPaint(dust, lines, soot);
   }

   int color(
      int material,
      int piece,
      Vec3d local,
      Vec3d normal,
      Vec3d view,
      Vec3d light,
      boolean gray,
      double ambient,
      int alpha,
      double tau,
      double seed,
      double edge
   ) {
      boolean inside = normal.dotProduct(view) < 0.0;
      if (inside) {
         normal = normal.multiply(-1.0);
      }

      boolean metal = material >= 4;
      double tint = material == 1 ? (gray ? 0.96 : 1.12) : (material == 3 ? 0.96 : 1.0);
      double sun = Math.max(0.0, normal.dotProduct(light));
      double sky = 0.55 + 0.45 * normal.y;
      double shade = (0.4 * sky + 0.8 * sun) * ambient;
      double half = Math.max(0.0, normal.dotProduct(light.add(view).normalize()));
      double gloss = Math.pow(half, 20.0) * (gray ? 0.22 : 0.1) * (metal ? 2 : 1);
      double rim = Math.pow(1.0 - Math.clamp(normal.dotProduct(view), 0.0, 1.0), 3.0) * 0.04;
      double spec = (gloss + rim) * ambient;
      double r = this.channel(gray, metal ? 0.07 : 0.05, metal ? 0.2 : 0.55, tint) * shade + spec;
      double g = this.channel(gray, metal ? 0.07 : 0.053, metal ? 0.2 : 0.57, tint) * shade + spec;
      double b = this.channel(gray, metal ? 0.075 : 0.057, metal ? 0.21 : 0.57, tint) * shade + spec;
      if (tau >= 0.0 && piece > 0) {
         double heat = Math.exp(-tau / (1.0 + 0.7 * hash11(piece * 3.7 + seed)));
         double dark = (1.0 - 0.75 * Math.min(1.0, tau * 5.0) * (0.45 + 0.55 * this.soot)) * (inside ? 0.4 : 1.0);
         double ember = Math.exp(-edge / 0.045) * heat;
         double flicker = 0.7 + 0.3 * noise2(tau * 11.0, (local.x + local.z) * 12.0);
         double sparks = 1.8 * flicker * ember;
         double hotEdge = Math.pow(ember, 4.0) * heat;
         double s = seed * 9.0;
         double hotSpots = ShahedTiming.smooth(0.72, 0.9, noise3(local.x * 14.0 + s, local.y * 14.0 + s, local.z * 14.0 + s))
            * heat
            * heat
            * 0.8
            * flicker;
         r = r * dark + sparks + hotEdge + hotSpots;
         g = g * dark + 0.33 * sparks + 0.78 * hotEdge + 0.3 * hotSpots;
         b = b * dark + 0.06 * sparks + 0.45 * hotEdge + 0.05 * hotSpots;
      }

      return alpha << 24 | ShahedVisual.rgb(r, g, b);
   }

   private double channel(boolean gray, double black, double light, double tint) {
      double base = (gray ? light : black) * tint * this.dust;
      return mix(base, gray ? base * 0.55 : base + 0.03, this.seams);
   }

   private static double band(double low, double high, double center, double width) {
      if (high - low < 1.0E-8) {
         return Math.abs(low - center) <= width ? 1.0 : 0.0;
      } else {
         return Math.max(0.0, Math.min(high, center + width) - Math.max(low, center - width)) / (high - low);
      }
   }

   private static double fract(double p) {
      return p - Math.floor(p);
   }

   static double mix(double a, double b, double t) {
      return a + (b - a) * t;
   }

   private static double fade(double a) {
      double t = fract(a);
      return t * t * (3.0 - 2.0 * t);
   }

   private static double hash11(double p) {
      p = fract(p * 0.1031);
      p *= p + 33.33;
      return fract(p * (p + p));
   }

   static double hash21(double x, double y) {
      x = fract(x * 0.1031);
      y = fract(y * 0.1031);
      double k = x * (y + 33.33) + y * (x + 33.33) + x * (x + 33.33);
      return fract((x + y + 2.0 * k) * (x + k));
   }

   private static double hash31(double x, double y, double z) {
      x = fract(x * 0.1031);
      y = fract(y * 0.1031);
      z = fract(z * 0.1031);
      double k = x * (z + 31.32) + y * (y + 31.32) + z * (x + 31.32);
      return fract((x + y + 2.0 * k) * (z + k));
   }

   static double noise2(double x, double y) {
      double a = Math.floor(x);
      double b = Math.floor(y);
      double u = fade(x);
      return mix(mix(hash21(a, b), hash21(a + 1.0, b), u), mix(hash21(a, b + 1.0), hash21(a + 1.0, b + 1.0), u), fade(y));
   }

   private static double noise3(double x, double y, double z) {
      double a = Math.floor(x);
      double b = Math.floor(y);
      double c = Math.floor(z);
      double u = fade(x);
      double v = fade(y);
      return mix(
         mix(mix(hash31(a, b, c), hash31(a + 1.0, b, c), u), mix(hash31(a, b + 1.0, c), hash31(a + 1.0, b + 1.0, c), u), v),
         mix(mix(hash31(a, b, c + 1.0), hash31(a + 1.0, b, c + 1.0), u), mix(hash31(a, b + 1.0, c + 1.0), hash31(a + 1.0, b + 1.0, c + 1.0), u), v),
         fade(z)
      );
   }

   private static double fbm3(double x, double y, double z) {
      double v = 0.0;

      for (double a = 0.5; a >= 0.125; a *= 0.5) {
         v += a * noise3(x, y, z);
         x = x * 2.07 + 11.3;
         y = y * 2.07 + 11.3;
         z = z * 2.07 + 11.3;
      }

      return v / 0.875;
   }
}
