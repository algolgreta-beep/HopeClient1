package dev.wtfpolar.effects.pulse;

import java.util.List;
import net.minecraft.util.math.Vec3d;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack.Entry;

record ShahedVisual(
   Vec3d origin,
   ShahedFlight flight,
   long startedAtNanos,
   double phase,
   boolean gray,
   double ambient,
   List<ShahedGround.Cell> ground,
   ShahedTargetVisual target,
   List<ShahedFragment.Path> debris,
   ShahedBlast blast
) {
   static final Vec3d LIGHT = new Vec3d(0.35F, 0.88F, 0.3F).normalize();

   void submit(EffectRenderContext context, Vec3d camera, long now) {
      long elapsed = now - this.startedAtNanos;
      if (elapsed >= 0L && elapsed < 10900000000L) {
         double seconds = elapsed * 1.0E-9;
         double tau = (elapsed - 1900000000L) * 1.0E-9;
         ShahedFlight.Frame frame = this.flight.frame(elapsed, this.phase);
         Vec3d offset = this.origin.subtract(camera);
         if (this.target != null) {
            this.target.submit(context, offset, frame, elapsed);
         }

         int alpha = channel(ShahedTiming.appear(seconds));
         if (alpha != 0) {
            MatrixStack poses = context.poseStack();
            poses.push();

            try {
               poses.translate(offset.x, offset.y, offset.z);
               if (!GameCompat.shahedGpuGeometry()) {
                  context.submitQuads((pose, vertices) -> {
                     if (tau < 0.0) {
                        this.drawFaces(pose, vertices, ShahedMesh.AIRFRAME, frame, null, offset, alpha, tau);
                        this.drawPropeller(pose, vertices, frame, null, seconds, alpha);
                     } else {
                        ShahedGround.render(this.ground, pose, vertices, tau, this.ambient);

                        for (ShahedFragment.Path path : this.debris) {
                           ShahedFragment fragment = path.at(tau);
                           if (fragment != null) {
                              this.drawFaces(pose, vertices, path.mesh().faces(), frame, fragment, offset, alpha, tau);
                              if (path.piece() == 3) {
                                 this.drawPropeller(pose, vertices, frame, fragment, seconds, alpha);
                              }
                           }
                        }
                     }
                  });
               }

               this.blast.submit(context, offset.multiply(-1.0), tau);
            } finally {
               poses.pop();
            }
         }
      }
   }

   private void drawFaces(
      Entry pose,
      VertexConsumer vertices,
      List<ShahedMesh.Face> faces,
      ShahedFlight.Frame frame,
      ShahedFragment fragment,
      Vec3d offset,
      int alpha,
      double tau
   ) {
      for (ShahedMesh.Face face : faces) {
         Vec3d center = transform(face.center(), frame, fragment);
         Vec3d normal = fragment == null ? frame.rotate(face.normal()) : fragment.rotate(face.normal());
         Vec3d view = offset.add(center).multiply(-1.0).normalize();
         int color = face.paint()
            .color(
               face.material(), face.piece(), face.center(), normal, view, LIGHT, this.gray, this.ambient, alpha, tau, this.phase / (Math.PI * 2), face.edge()
            );
         vertex(pose, vertices, transform(face.a(), frame, fragment), color);
         vertex(pose, vertices, transform(face.b(), frame, fragment), color);
         vertex(pose, vertices, transform(face.c(), frame, fragment), color);
         vertex(pose, vertices, transform(face.d(), frame, fragment), color);
      }
   }

   private void drawPropeller(Entry pose, VertexConsumer out, ShahedFlight.Frame frame, ShahedFragment fragment, double seconds, int alpha) {
      int slices = 48;
      double[] radii = new double[]{0.0, 0.4, 0.7, 0.86, 0.93, 0.97, 1.0};
      double angle = ShahedTiming.propAngle(seconds);
      double blur = ShahedTiming.propBlur(seconds);
      double shade = (this.gray ? 0.16 : 0.04) * (0.5 + 0.5 * this.ambient) * (fragment == null ? 1.0 : 0.6);
      int color = rgb(shade, shade, shade);

      for (int i = 0; i < 48; i++) {
         double a = angle + (Math.PI * 2) * i / 48.0;
         double b = angle + (Math.PI * 2) * (i + 1) / 48.0;

         for (int j = 1; j < radii.length; j++) {
            double inner = radii[j - 1];
            double outer = radii[j];
            int ai = propOpacity(a - angle, inner, blur, alpha);
            int ao = propOpacity(a - angle, outer, blur, alpha);
            int bi = propOpacity(b - angle, inner, blur, alpha);
            int bo = propOpacity(b - angle, outer, blur, alpha);
            if ((ai | ao | bi | bo) != 0) {
               vertex(pose, out, transform(propVertex(a, inner), frame, fragment), ai << 24 | color);
               vertex(pose, out, transform(propVertex(a, outer), frame, fragment), ao << 24 | color);
               vertex(pose, out, transform(propVertex(b, outer), frame, fragment), bo << 24 | color);
               vertex(pose, out, transform(propVertex(b, inner), frame, fragment), bi << 24 | color);
            }
         }
      }
   }

   private static int propOpacity(double theta, double rn, double blur, int alpha) {
      double w = 0.36 - 0.23 * rn;
      double b = Math.min(blur, Math.PI - w);
      double ph = theta - Math.PI * Math.floor((theta + b) / Math.PI);
      double soft = 0.02 + 0.1 * b / Math.PI;
      double blade = ShahedTiming.smooth(-b - soft, -b + soft, ph) * (1.0 - ShahedTiming.smooth(w - soft, w + soft, ph)) * w / (w + b);
      blade *= 1.0 - ShahedTiming.smooth(0.93, 1.0, rn);
      double ring = ShahedTiming.smooth(0.86, 0.93, rn) * (1.0 - ShahedTiming.smooth(0.93, 0.99, rn)) * 0.22 * b / Math.PI;
      return (int)Math.round(alpha * Math.clamp(Math.max(blade, ring) * (1.0 - 0.15 * b / Math.PI), 0.0, 1.0));
   }

   private static Vec3d propVertex(double angle, double rn) {
      double r = 0.075 + rn * 0.315;
      return new Vec3d(-1.79, r * Math.sin(angle), r * Math.cos(angle));
   }

   private static Vec3d transform(Vec3d p, ShahedFlight.Frame frame, ShahedFragment fragment) {
      return fragment == null ? frame.position().add(frame.rotate(p)) : fragment.transform(p);
   }

   static void vertex(Entry pose, VertexConsumer out, Vec3d p, int argb) {
      out.vertex(pose, (float)p.x, (float)p.y, (float)p.z).color(argb);
   }

   static int rgb(double r, double g, double b) {
      return channel(r) << 16 | channel(g) << 8 | channel(b);
   }

   static int channel(double value) {
      return (int)Math.round(255.0 * Math.clamp(value, 0.0, 1.0));
   }
}
