package dev.wtfpolar.menu.gfx;

public final class Homography {
   private final double a;
   private final double b;
   private final double c;
   private final double d;
   private final double e;
   private final double f;
   private final double g;
   private final double h;

   private Homography(double a, double b, double c, double d, double e, double f, double g, double h) {
      this.a = a;
      this.b = b;
      this.c = c;
      this.d = d;
      this.e = e;
      this.f = f;
      this.g = g;
      this.h = h;
   }

   public static Homography unitSquare(double[] xs, double[] ys) {
      double dx1 = xs[1] - xs[2];
      double dx2 = xs[3] - xs[2];
      double dx3 = xs[0] - xs[1] + xs[2] - xs[3];
      double dy1 = ys[1] - ys[2];
      double dy2 = ys[3] - ys[2];
      double dy3 = ys[0] - ys[1] + ys[2] - ys[3];
      double den = dx1 * dy2 - dx2 * dy1;
      double g = 0.0;
      double h = 0.0;
      if (Math.abs(dx3) > 1.0E-9 || Math.abs(dy3) > 1.0E-9) {
         if (Math.abs(den) < 1.0E-9) {
            den = 1.0E-9;
         }

         g = (dx3 * dy2 - dx2 * dy3) / den;
         h = (dx1 * dy3 - dx3 * dy1) / den;
      }

      double a = xs[1] - xs[0] + g * xs[1];
      double b = xs[3] - xs[0] + h * xs[3];
      double c = xs[0];
      double d = ys[1] - ys[0] + g * ys[1];
      double e = ys[3] - ys[0] + h * ys[3];
      double f = ys[0];
      return new Homography(a, b, c, d, e, f, g, h);
   }

   public double w(double u, double v) {
      return this.g * u + this.h * v + 1.0;
   }

   public double x(double u, double v) {
      return (this.a * u + this.b * v + this.c) / this.w(u, v);
   }

   public double y(double u, double v) {
      return (this.d * u + this.e * v + this.f) / this.w(u, v);
   }

   public double[] invert(double x, double y) {
      double m00 = this.a - x * this.g;
      double m01 = this.b - x * this.h;
      double m10 = this.d - y * this.g;
      double m11 = this.e - y * this.h;
      double det = m00 * m11 - m01 * m10;
      if (Math.abs(det) < 1.0E-9) {
         return null;
      }

      double r0 = x - this.c;
      double r1 = y - this.f;
      return new double[]{(r0 * m11 - m01 * r1) / det, (m00 * r1 - m10 * r0) / det};
   }
}
