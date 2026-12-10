package dev.wtfpolar.effects.pulse;

import java.util.Arrays;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;

record EnergyVisual(EffectMode mode, Vec3d origin, double height, int rgb, long startedAtNanos) {
   private static final int BOLT_ROWS = 56;
   private static final int RING_STEPS = 96;
   private static final int TRANSPARENT = 16777215;
   private static final double[] BOLT_X = new double[]{
      -0.5, -0.32, -0.24, -0.18, -0.13, -0.09, -0.06, -0.035, -0.018, -0.009, 0.0, 0.009, 0.018, 0.035, 0.06, 0.09, 0.13, 0.18, 0.24, 0.32, 0.5
   };

   void submit(EffectRenderContext context, Vec3d camera, long now) {
      long elapsed = now - this.startedAtNanos;
      if (elapsed >= 0L && elapsed < this.mode.durationNanos) {
         double t = Math.round(255.0 * elapsed / this.mode.durationNanos) / 255.0;
         if (!(t >= 1.0)) {
            Vec3d relative = this.origin.subtract(camera);
            MatrixStack poses = context.poseStack();
            poses.push();

            try {
               poses.translate(relative.x, relative.y, relative.z);
               context.submitQuads((pose, out) -> {
                  if (this.mode == EffectMode.LIGHTNING) {
                     this.bolt(pose, out, relative, t);
                  } else {
                     this.shock(pose, out, t);
                  }
               });
            } finally {
               poses.pop();
            }
         }
      }
   }

   private void bolt(Entry pose, VertexConsumer out, Vec3d relative, double t) {
      if (t != 0.0) {
         Vec3d right = new Vec3d(-relative.z, 0.0, relative.x).normalize();
         if (right.lengthSquared() == 0.0) {
            right = new Vec3d(1.0, 0.0, 0.0);
         }

         Vec3d across = right.multiply(2.0);
         double length = 28.0 + this.height;
         double fade = ShahedTiming.smooth(0.0, 0.1, t) * (1.0 - ShahedTiming.smooth(0.5, 1.0, t));
         int columns = BOLT_X.length;
         int[] colors = new int[57 * columns];

         for (int row = 0; row <= 56; row++) {
            double y = row / 56.0;

            for (int col = 0; col < columns; col++) {
               colors[row * columns + col] = this.boltColor(BOLT_X[col], y, t, fade);
            }
         }

         for (int row = 0; row < 56; row++) {
            double y0 = length * row / 56.0;
            double y1 = length * (row + 1) / 56.0;

            for (int col = 0; col < columns - 1; col++) {
               int first = row * columns + col;
               int next = first + columns;
               if (!invisible(colors[first], colors[first + 1], colors[next], colors[next + 1])) {
                  Vec3d a = across.multiply(BOLT_X[col]);
                  Vec3d b = across.multiply(BOLT_X[col + 1]);
                  ShahedVisual.vertex(pose, out, a.add(0.0, y0, 0.0), colors[first]);
                  ShahedVisual.vertex(pose, out, b.add(0.0, y0, 0.0), colors[first + 1]);
                  ShahedVisual.vertex(pose, out, b.add(0.0, y1, 0.0), colors[next + 1]);
                  ShahedVisual.vertex(pose, out, a.add(0.0, y1, 0.0), colors[next]);
               }
            }
         }
      }
   }

   private int boltColor(double x, double y, double t, double fade) {
      double beam = gaussian(x, 0.015 + 0.008 * Math.sin(t * 50.0)) * 2.0;
      double a = x - (fbm(x * 18.0, y * 10.0 - t * 35.0) - 0.5) * 0.3;
      double b = x - (fbm(x * 22.0 + 5.0, y * 8.0 - t * 28.0 + 3.0) - 0.5) * 0.4;
      double c = x - (fbm(x * 30.0 - 2.0, y * 12.0 - t * 40.0 - 1.0) - 0.5) * 0.2;
      double energy = (beam + Math.exp(-a * a / 0.004) + Math.exp(-b * b / 0.006) * 0.5 + Math.exp(-c * c / 0.002) * 0.4)
         * (0.75 + 0.25 * noise(t * 60.0, y * 15.0));
      return this.color(energy * 0.5, energy * fade * ShahedTiming.smooth(0.0, 0.05, y));
   }

   private void shock(Entry pose, VertexConsumer out, double t) {
      double eased = 1.0 - Math.pow(1.0 - t, 3.0);
      double r1 = eased * 0.4;
      double r2 = eased * 0.28;
      double w1 = Math.max(0.005, 0.035 * (1.0 - eased));
      double w2 = Math.max(0.003, 0.02 * (1.0 - eased));
      double[] radii = new double[]{
         0.0,
         0.025,
         0.06,
         0.09,
         0.14,
         0.2,
         0.3,
         0.4,
         0.44,
         0.5,
         r1,
         r1 - w1,
         r1 + w1,
         r1 - 3.0 * w1,
         r1 + 3.0 * w1,
         r2,
         r2 - w2,
         r2 + w2,
         r2 - 3.0 * w2,
         r2 + 3.0 * w2
      };

      for (int i = 0; i < radii.length; i++) {
         radii[i] = Math.clamp(radii[i], 0.0, 0.5);
      }

      Arrays.sort(radii);
      double fade = (1.0 - ShahedTiming.smooth(0.2, 1.0, t)) * (1.0 - eased * 0.6);
      int[][] colors = new int[radii.length][97];

      for (int k = 0; k < radii.length; k++) {
         for (int i = 0; i <= 96; i++) {
            double angle = (Math.PI * 2) * i / 96.0;
            colors[k][i] = this.shockColor(radii[k], angle > Math.PI ? angle - (Math.PI * 2) : angle, t, r1, r2, w1, w2, fade);
         }
      }

      for (int k = 1; k < radii.length; k++) {
         double a = radii[k - 1];
         double b = radii[k];
         if (a != b) {
            for (int i = 0; i < 96; i++) {
               double u = (Math.PI * 2) * i / 96.0;
               double v = (Math.PI * 2) * (i + 1) / 96.0;
               int au = colors[k - 1][i];
               int av = colors[k - 1][i + 1];
               int bu = colors[k][i];
               int bv = colors[k][i + 1];
               if (!invisible(au, av, bu, bv)) {
                  ringVertex(pose, out, a, u, au);
                  ringVertex(pose, out, a, v, av);
                  ringVertex(pose, out, b, v, bv);
                  ringVertex(pose, out, b, u, bu);
               }
            }
         }
      }
   }

   private int shockColor(double d, double a, double t, double r1, double r2, double w1, double w2, double fade) {
      double ring = gaussian(d - r1, w1);
      double flash = Math.exp(-d * d / 0.008) * (1.0 - ShahedTiming.smooth(0.0, 0.2, t)) * 3.0;
      double rays = Math.pow(Math.max(0.0, Math.sin(a * 12.0 + t * 5.0)), 8.0) * Math.exp(-d * d / 0.015) * (1.0 - ShahedTiming.smooth(0.0, 0.35, t)) * 0.4;
      double energy = ring * (0.6 + 0.4 * noise(a * 4.0 + t * 6.0, d * 25.0 - t * 10.0)) + 0.4 * gaussian(d - r2, w2) + flash + rays;
      return this.color(flash * 0.3 + ring * 0.15, energy * fade * (1.0 - ShahedTiming.smooth(0.44, 0.5, d)));
   }

   private static void ringVertex(Entry pose, VertexConsumer out, double r, double a, int color) {
      out.vertex(pose, (float)(10.0 * r * Math.cos(a)), 0.05F, (float)(10.0 * r * Math.sin(a))).color(color);
   }

   private int color(double white, double opacity) {
      if (opacity < 0.01) {
         return 16777215;
      }

      double t = Math.clamp(white, 0.0, 1.0);
      int color = ShahedVisual.rgb(
         mix((this.rgb >>> 16 & 0xFF) / 255.0, 1.0, t), mix((this.rgb >>> 8 & 0xFF) / 255.0, 1.0, t), mix((this.rgb & 0xFF) / 255.0, 1.0, t)
      );
      return ShahedVisual.channel(opacity) << 24 | color;
   }

   private static boolean invisible(int a, int b, int c, int d) {
      return (a | b | c | d) >>> 24 == 0;
   }

   private static double gaussian(double x, double w) {
      return Math.exp(-x * x / (w * w));
   }

   private static double mix(double a, double b, double f) {
      return a + (b - a) * f;
   }

   private static double hash(double x, double y) {
      double z = Math.sin(x * 127.1 + y * 311.7) * 43758.5453;
      return z - Math.floor(z);
   }

   private static double noise(double x, double y) {
      double a = Math.floor(x);
      double b = Math.floor(y);
      double u = ShahedTiming.smooth(0.0, 1.0, x - a);
      double v = ShahedTiming.smooth(0.0, 1.0, y - b);
      return mix(mix(hash(a, b), hash(a + 1.0, b), u), mix(hash(a, b + 1.0), hash(a + 1.0, b + 1.0), u), v);
   }

   private static double fbm(double x, double y) {
      double value = 0.0;
      double amp = 0.5;
      int i = 0;

      while (i < 5) {
         value += amp * noise(x, y);
         i++;
         amp *= 0.5;
         x *= 2.0;
         y *= 2.0;
      }

      return value;
   }
}
