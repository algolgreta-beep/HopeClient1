package dev.wtfpolar.menu.gfx;

import java.awt.geom.AffineTransform;
import java.awt.geom.Area;
import java.awt.geom.Path2D.Double;

public final class GhostShape {
   private static final float[][] OUTLINE = new float[][]{
      {538.0F, 55.0F},
      {662.0F, 77.0F},
      {746.0F, 143.0F},
      {769.0F, 243.0F},
      {800.0F, 320.0F},
      {908.0F, 351.0F},
      {977.0F, 415.0F},
      {892.0F, 458.0F},
      {854.0F, 505.0F},
      {908.0F, 597.0F},
      {892.0F, 682.0F},
      {815.0F, 674.0F},
      {769.0F, 735.0F},
      {692.0F, 751.0F},
      {615.0F, 689.0F},
      {508.0F, 735.0F},
      {438.0F, 843.0F},
      {397.0F, 943.0F},
      {346.0F, 843.0F},
      {277.0F, 751.0F},
      {177.0F, 689.0F},
      {131.0F, 605.0F},
      {185.0F, 558.0F},
      {31.0F, 482.0F},
      {138.0F, 397.0F},
      {200.0F, 335.0F},
      {77.0F, 266.0F},
      {231.0F, 266.0F},
      {323.0F, 289.0F},
      {346.0F, 182.0F},
      {415.0F, 89.0F}
   };
   private static final float[][] HOLES = new float[][]{
      {486.0F, 214.0F, 60.0F, 40.0F, -16.0F}, {668.0F, 230.0F, 46.0F, 62.0F, 20.0F}, {548.0F, 398.0F, 30.0F, 70.0F, 10.0F}
   };

   private GhostShape() {
   }

   public static Area area(double x, double y, double size, boolean withFace) {
      Double path = new Double();
      int n = OUTLINE.length;

      for (int i = 0; i < n; i++) {
         float[] p0 = OUTLINE[(i - 1 + n) % n];
         float[] p1 = OUTLINE[i];
         float[] p2 = OUTLINE[(i + 1) % n];
         float[] p3 = OUTLINE[(i + 2) % n];
         if (i == 0) {
            path.moveTo(p1[0], p1[1]);
         }

         path.curveTo(p1[0] + (p2[0] - p0[0]) / 6.0, p1[1] + (p2[1] - p0[1]) / 6.0, p2[0] - (p3[0] - p1[0]) / 6.0, p2[1] - (p3[1] - p1[1]) / 6.0, p2[0], p2[1]);
      }

      path.closePath();
      Area area = new Area(path);
      if (withFace) {
         for (float[] h : HOLES) {
            java.awt.geom.Ellipse2D.Double e = new java.awt.geom.Ellipse2D.Double(-h[2], -h[3], h[2] * 2.0F, h[3] * 2.0F);
            AffineTransform t = new AffineTransform();
            t.translate(h[0], h[1]);
            t.rotate(Math.toRadians(h[4]));
            area.subtract(new Area(t.createTransformedShape(e)));
         }
      }

      AffineTransform fit = new AffineTransform();
      fit.translate(x, y);
      fit.scale(size / 1000.0, size / 1000.0);
      area.transform(fit);
      return area;
   }
}
