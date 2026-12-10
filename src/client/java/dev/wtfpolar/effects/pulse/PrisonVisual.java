package dev.wtfpolar.effects.pulse;

import net.minecraft.util.math.Vec3d;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;

record PrisonVisual(Vec3d origin, Vec3d front, double height, double ambient, long startedAtNanos) {
   private static final double TEAR_START = 2.25;
   static final double RETRACT = 3.35;
   static final double CLOSE = 3.8;
   static final double LAND = 4.2;
   private static final double DISSOLVE = 6.0;
   private static final double DISSOLVE_END = 6.65;
   private static final double END = 6.8;
   private static final Vec3d UP = new Vec3d(0.0, 1.0, 0.0);
   private static final int SPOKES = 12;
   private static final int RIBBON_STEPS = 10;
   private static final double[][] EYE_X = new double[][]{
      {0.0}, {-0.48, 0.48}, {-0.54, 0.0, 0.54}, {-0.5, 0.5, -0.5, 0.5}, {-0.56, 0.56, -0.56, 0.56, 0.0}, {-0.5, 0.5, -0.5, 0.5, -0.5, 0.5}
   };
   private static final double[][] EYE_Y = new double[][]{
      {0.0}, {0.48, -0.48}, {0.54, 0.0, -0.54}, {0.5, 0.5, -0.5, -0.5}, {0.56, 0.56, -0.56, -0.56, 0.0}, {0.6, 0.6, 0.0, 0.0, -0.6, -0.6}
   };

   static PrisonVisual facing(Vec3d origin, Vec3d camera, double height, double ambient, long start) {
      Vec3d flat = new Vec3d(camera.x - origin.x, 0.0, camera.z - origin.z).normalize();
      return new PrisonVisual(origin, flat.lengthSquared() > 0.0 ? flat : new Vec3d(0.0, 0.0, 1.0), height, ambient, start);
   }

   void submit(EffectRenderContext context, Vec3d camera, long now) {
      double t = (now - this.startedAtNanos) * 1.0E-9;
      if (!(t <= 0.0) && !(t >= 6.8)) {
         MatrixStack poses = context.poseStack();
         poses.push();

         try {
            poses.translate(
               this.origin.x - camera.x, this.origin.y - camera.y, this.origin.z - camera.z
            );
            context.submitQuads(
               (pose, out) -> {
                  PrisonVisual.Mesh mesh = new PrisonVisual.Mesh(pose, out, this.ambient);
                  Vec3d across = UP.crossProduct(this.front);
                  Vec3d gate = UP.multiply(this.height * 0.68 + 0.25).subtract(this.front.multiply(0.8));
                  double gather = ease(3.35, 3.8, t);
                  double flight = ease(3.8, 4.2, t);
                  double dissolve = ease(6.0, 6.65, t);
                  double dieSize = (0.28 + 0.12 * (1.0 - gather)) * (1.0 - dissolve);
                  Vec3d die = gate.lerp(UP.multiply(this.height * 0.7 + 0.25), ease(0.0, 0.78, t))
                     .lerp(UP.multiply(dieSize + 0.02), flight);
                  if (t < 3.8) {
                     this.gate(mesh, across, gate, die, t, gather);
                  }

                  if (t >= 2.25 && t < 3.8) {
                     this.ribbons(mesh, across, gate, die, t, gather);
                  }

                  double yaw = t * (0.8 + 1.3 * (1.0 - flight)) + flight * 1.5;
                  Vec3d u = across.multiply(Math.cos(yaw)).add(this.front.multiply(Math.sin(yaw)));
                  Vec3d v = u.crossProduct(UP);
                  double emerge = ease(0.0, 0.42, t);
                  double opening = ease(0.6, 1.05, t) * (1.0 - ease(3.35, 3.8, t));
                  mesh.box(die, u, UP, v, dieSize * emerge, dieSize * emerge, dieSize * emerge, 1, opening, ease(4.26, 5.26, t));
               }
            );
         } finally {
            poses.pop();
         }
      }
   }

   private void gate(PrisonVisual.Mesh m, Vec3d across, Vec3d center, Vec3d die, double t, double gather) {
      double size = ease(0.0, 0.42, t) * (1.0 - gather);
      if (!(size < 0.001)) {
         center = center.lerp(die, gather);
         double tear = ease(2.13, 3.35, t);
         double x = 1.55 * size;
         double y = Math.min(1.45, this.height * 0.32 + 0.48) * size;

         for (int i = 0; i < 12; i++) {
            double a = i * (Math.PI * 2) / 12.0 + 0.045 * Math.sin(i * 9.7);
            double b = (i + 1) * (Math.PI * 2) / 12.0 + 0.045 * Math.sin((i + 1) % 12 * 9.7);
            Vec3d left = oval(across, a, x, y);
            Vec3d right = oval(across, b, x, y);
            Vec3d mid = left.add(right).multiply(0.5);
            Vec3d shift = mid.multiply(tear * 0.3).subtract(this.front.multiply(tear * 0.18));
            Vec3d sector = center.add(shift);
            double gap = tear * 0.16;
            Vec3d innerA = sector.add(left.lerp(mid, gap).multiply(0.39 + tear * 0.23));
            Vec3d innerB = sector.add(right.lerp(mid, gap).multiply(0.39 + tear * 0.23));
            Vec3d outerA = sector.add(left.lerp(mid, gap));
            Vec3d outerB = sector.add(right.lerp(mid, gap));
            m.quad(innerA, outerA, outerB, innerB, i % 3 == 0 ? 7348520 : 4789020);
            Vec3d rim = sector.add(mid.multiply(1.01));
            double s = (0.14 + 0.07 * Math.sin(i * 8.13)) * size;
            m.box(rim, across, UP, this.front, s, s * 0.9, s * 0.83, 0, 0.0, 0.0);
         }

         double eye = ease(0.42, 0.78, t) * (1.0 - ease(2.13, 2.9, t));
         m.eye(center.add(this.front.multiply(0.02)), across, UP, this.front, x * 0.48 * (1.0 - 0.85 * tear), eye, 0.0, true);

         for (int i = 0; i < 4; i++) {
            Vec3d p = center.add(across.multiply((i % 2 == 0 ? -1 : 1) * x * 0.52))
               .add(UP.multiply((i < 2 ? 1 : -1) * y * 0.48))
               .add(this.front.multiply(0.035));
            m.box(p, across, UP, this.front, 0.038 * size, 0.038 * size, 0.15 * size * (1.0 - tear), 2, 0.0, 0.0);
         }
      }
   }

   private void ribbons(PrisonVisual.Mesh m, Vec3d across, Vec3d gate, Vec3d die, double t, double gather) {
      double extend = ease(2.25, 2.75, t);
      double radius = extend * (1.0 - gather) * 1.2;

      for (int i = 0; i < 12; i++) {
         Vec3d previous = die;

         for (int j = 1; j <= 10; j++) {
            double f = j / 10.0;
            double angle = i * (Math.PI * 2) / 12.0 + f * 1.4 + t * 1.5;
            double r = radius * Math.sin(f * Math.PI * 0.66);
            Vec3d p = die.lerp(gate, f * (1.0 - gather))
               .add(oval(across, angle, r, r * 0.75))
               .add(this.front.multiply(radius * f * Math.cos(angle * 0.5)));
            Vec3d side = p.subtract(previous).crossProduct(this.front).normalize().multiply(0.055 * extend * (1.0 - gather));
            m.quad(previous.subtract(side), p.subtract(side), p.add(side), previous.add(side), j % 2 == 0 ? 5246999 : 2820107);
            if (j % 3 == 0) {
               double s = 0.105 * extend * (1.0 - gather);
               Vec3d u = across.multiply(Math.cos(angle)).add(UP.multiply(Math.sin(angle)));
               Vec3d v = this.front.crossProduct(u);
               m.box(p, u, v, this.front, s, s * 1.4, s * 0.82, 0, 0.0, 0.0);
            }

            previous = p;
         }
      }
   }

   private static Vec3d oval(Vec3d across, double angle, double x, double y) {
      return across.multiply(Math.cos(angle) * x).add(UP.multiply(Math.sin(angle) * y));
   }

   private static double ease(double a, double b, double t) {
      double f = Math.clamp((t - a) / (b - a), 0.0, 1.0);
      return f * f * (3.0 - 2.0 * f);
   }

   private record Mesh(Entry pose, VertexConsumer out, double ambient) {
      private static final Vec3d LIGHT = new Vec3d(0.35, 0.85, 0.4).normalize();

      void box(Vec3d p, Vec3d x, Vec3d y, Vec3d z, double hx, double hy, double hz, int material, double open, double stone) {
         if (!(Math.min(hx, Math.min(hy, hz)) < 0.001)) {
            this.face(p.add(z.multiply(hz)), x, y, z, hx, hy, material, 1, open, stone);
            this.face(p.subtract(z.multiply(hz)), x.multiply(-1.0), y, z.multiply(-1.0), hx, hy, material, 6, open, stone);
            this.face(p.add(y.multiply(hy)), x, z.multiply(-1.0), y, hx, hz, material, 2, open, stone);
            this.face(p.subtract(y.multiply(hy)), x, z, y.multiply(-1.0), hx, hz, material, 5, open, stone);
            this.face(p.add(x.multiply(hx)), z.multiply(-1.0), y, x, hz, hy, material, 3, open, stone);
            this.face(p.subtract(x.multiply(hx)), z, y, x.multiply(-1.0), hz, hy, material, 4, open, stone);
         }
      }

      void face(Vec3d p, Vec3d u, Vec3d v, Vec3d normal, double x, double y, int material, int n, double open, double stone) {
         boolean lit = normal.dotProduct(LIGHT) > 0.04;

         int shade = switch (material) {
            case 0 -> lit ? 12725791 : 6361358;
            case 1 -> lit ? 9707817 : 3345167;
            default -> lit ? 5265253 : 2172462;
         };
         Vec3d a = u.multiply(x);
         Vec3d b = v.multiply(y);
         this.quad(
            p.subtract(a).subtract(b),
            p.add(a).subtract(b),
            p.add(a).add(b),
            p.subtract(a).add(b),
            material == 2 ? 1580325 : 2360844
         );
         Vec3d q = p.add(normal.multiply(6.0E-4));
         a = a.multiply(0.91);
         b = b.multiply(0.91);
         this.quad(
            q.subtract(a).subtract(b),
            q.add(a).subtract(b),
            q.add(a).add(b),
            q.subtract(a).add(b),
            mix(shade, lit ? 10070202 : 6714761, stone)
         );
         if (material == 1) {
            for (int i = 0; i < n; i++) {
               Vec3d pupil = q.add(normal.multiply(0.001))
                  .add(u.multiply(PrisonVisual.EYE_X[n - 1][i] * x))
                  .add(v.multiply(PrisonVisual.EYE_Y[n - 1][i] * y));
               double tilt = n == 1 ? 0.06 : 0.22 + 0.07 * Math.sin(n * 17.3 + i * 7.13);
               Vec3d eyeX = u.multiply(Math.cos(tilt)).add(v.multiply(Math.sin(tilt)));
               Vec3d eyeY = v.multiply(Math.cos(tilt)).subtract(u.multiply(Math.sin(tilt)));
               this.eye(
                  pupil,
                  eyeX,
                  eyeY,
                  normal,
                  Math.min(x, y) * (n == 1 ? 0.6 : (n >= 5 ? 0.3 : 0.34)),
                  Math.clamp(open * 1.8 - i % 4 * 0.22, 0.0, 1.0),
                  stone,
                  false
               );
            }
         }
      }

      void eye(Vec3d p, Vec3d u, Vec3d v, Vec3d n, double w, double open, double stone, boolean gate) {
         if (!(w < 0.001)) {
            int ink = mix(2687752, 2502200, stone);

            for (int i = 0; i < 12; i++) {
               double a = -1.0 + i / 6.0;
               double b = -1.0 + (i + 1) / 6.0;
               Vec3d l = p.add(u.multiply(a * w));
               Vec3d r = p.add(u.multiply(b * w));
               double la = Math.max(0.0, 1.0 - a * a);
               double rb = Math.max(0.0, 1.0 - b * b);
               double sagA = -0.12 * la * (1.0 - open);
               double sagB = -0.12 * rb * (1.0 - open);
               double topA = 0.4 * open * Math.pow(la, 0.72) * (1.0 + 0.12 * a);
               double topB = 0.4 * open * Math.pow(rb, 0.72) * (1.0 + 0.12 * b);
               double lowA = 0.25 * open * Math.pow(la, 0.95);
               double lowB = 0.25 * open * Math.pow(rb, 0.95);
               this.quad(
                  l.add(v.multiply((sagA - lowA - 0.06 * la) * w)),
                  r.add(v.multiply((sagB - lowB - 0.06 * rb) * w)),
                  r.add(v.multiply((sagB + topB + 0.1 * rb) * w)),
                  l.add(v.multiply((sagA + topA + 0.1 * la) * w)),
                  ink
               );
               if (!(open <= 0.02)) {
                  l = l.add(n.multiply(6.0E-4));
                  r = r.add(n.multiply(6.0E-4));
                  this.quad(
                     l.add(v.multiply((sagA - lowA) * w)),
                     r.add(v.multiply((sagB - lowB) * w)),
                     r.add(v.multiply((sagB + topB) * w)),
                     l.add(v.multiply((sagA + topA) * w)),
                     gate ? 14675161 : 15788251
                  );
               }
            }

            if (!(open <= 0.02)) {
               Vec3d iris = p.add(n.multiply(0.0012)).add(v.multiply(0.035 * w));
               this.disk(iris, u, v, 0.19 * w, 0.19 * w * open, 8393501);
               this.disk(iris.add(n.multiply(6.0E-4)), u, v, 0.07 * w, 0.09 * w * open, 2228229);
               this.disk(
                  iris.add(n.multiply(0.0012)).subtract(u.multiply(0.065 * w)).add(v.multiply(0.08 * w * open)),
                  u,
                  v,
                  0.035 * w,
                  0.032 * w * open,
                  16770793
               );
            }
         }
      }

      void disk(Vec3d center, Vec3d u, Vec3d v, double x, double y, int color) {
         for (int i = 0; i < 12; i++) {
            double a = i * (Math.PI * 2) / 12.0;
            double b = (i + 1) * (Math.PI * 2) / 12.0;
            Vec3d p = center.add(u.multiply(Math.cos(a) * x)).add(v.multiply(Math.sin(a) * y));
            Vec3d q = center.add(u.multiply(Math.cos(b) * x)).add(v.multiply(Math.sin(b) * y));
            this.quad(center, p, q, q, color);
         }
      }

      void quad(Vec3d a, Vec3d b, Vec3d c, Vec3d d, int color) {
         int rgb = 0xFF000000 | mix(0, color, this.ambient);
         ShahedVisual.vertex(this.pose, this.out, a, rgb);
         ShahedVisual.vertex(this.pose, this.out, b, rgb);
         ShahedVisual.vertex(this.pose, this.out, c, rgb);
         ShahedVisual.vertex(this.pose, this.out, d, rgb);
      }

      private static int mix(int a, int b, double t) {
         int color = 0;

         for (int s = 0; s <= 16; s += 8) {
            color |= (int)Math.round((a >> s & 0xFF) * (1.0 - t) + (b >> s & 0xFF) * t) << s;
         }

         return color;
      }
   }
}
