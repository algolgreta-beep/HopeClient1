package dev.wtfpolar.effects.pulse;

import java.util.List;
import net.minecraft.util.math.Vec3d;

final class ShahedVolume {
   private static final float END = 2.2999997F;
   private final Vec3d ground;
   private final double seed;
   private final double ambient;
   private final boolean grounded;
   private final Vec3d wind;
   private final List<Vec3d> jetVelocities;

   ShahedVolume(Vec3d ground, double seed, double ambient, boolean grounded, Vec3d wind, List<Vec3d> jetVelocities) {
      this.ground = ground;
      this.seed = seed;
      this.ambient = ambient;
      this.grounded = grounded;
      this.wind = wind;
      this.jetVelocities = List.copyOf(jetVelocities);
   }

   static double surgeFrontRadius(double tau) {
      return tau < 0.0 ? 0.0 : 7.5F * rise((float)tau, 0.28F);
   }

   static double surgeWidth(double tau) {
      return 0.3F + 0.6F * (float)tau;
   }

   private static float surgeHeight(float tau) {
      return 0.25F + 0.75F * (1.0F - exp(-2.0F * tau));
   }

   private static float surgeDensity(float tau) {
      return tau < 0.0F ? 0.0F : 1.8F * smooth(0.01F, 0.06F, tau) * exp(-tau / 0.8F) * tail(tau, 0.6F);
   }

   ShahedVolume.FireParameters fireParameters(Vec3d cameraLocal, double seconds) {
      float tau = (float)seconds;
      float distance = (float)cameraLocal.distanceTo(this.ground);
      float horizontal = (float)Math.hypot(cameraLocal.x - this.ground.x, cameraLocal.z - this.ground.z);
      float radius = tau < 0.0F ? 0.0F : Math.min(3.0F * rise(tau, 0.055F) + 0.45F * tau, Math.max(0.9F, distance * 0.5F));
      float puffRadius = Math.min(0.8F + 1.3F * (1.0F - exp(-tau * 2.0F)), radius * 0.8F);
      Vec3d dome = this.ground.add(0.0, radius * 0.35F + 0.12F * tau, 0.0);
      Vec3d puff = this.ground.add(this.wind.multiply(tau)).add(0.0, radius * 0.5F + 3.0F * rise(tau, 0.6F) + 0.45F * tau, 0.0);
      float density = tau < 0.0F ? 0.0F : 3.6F * smooth(0.0F, 0.015F, tau) * exp(-tau / 0.95F) * tail(tau, 0.8F);
      float puffDensity = 4.0F * smooth(0.03F, 0.2F, tau) * (1.0F - 0.45F * smooth(0.9F, 1.9F, tau)) * tail(tau, 0.9F);
      float front = this.grounded ? Math.min((float)surgeFrontRadius(tau), Math.max(3.0F, horizontal * 0.85F)) : 0.0F;
      float height = surgeHeight(tau);
      float width = (float)surgeWidth(tau);
      float jets = this.grounded && tau >= 0.0F ? 6.0F * smooth(0.0F, 0.02F, tau) * (1.0F - smooth(0.25F, 0.95F, tau)) : 0.0F;
      float travel = tau < 0.0F ? 0.0F : rise(tau, 0.1F);
      float gravity = 4.9F * tau * tau;
      Vec3d[] tips = new Vec3d[this.jetVelocities.size()];
      double[] thickness = new double[tips.length];
      double highest = this.ground.y;
      double widest = 0.0;

      for (int i = 0; i < tips.length; i++) {
         Vec3d velocity = this.jetVelocities.get(i);
         Vec3d point = this.ground.add(velocity.multiply(travel));
         tips[i] = new Vec3d(point.x, Math.max(this.ground.y + 0.1F, point.y - gravity), point.z);
         thickness[i] = 0.7F + 0.1F * ((float)velocity.length() - 5.5F);
         highest = Math.max(highest, tips[i].y);
         widest = Math.max(widest, Math.hypot(tips[i].x - this.ground.x, tips[i].z - this.ground.z));
      }

      double top = Math.max(Math.max(dome.y + radius * 1.2F, puff.y + puffRadius * 1.4F), highest + 0.8F);
      double bottom = this.ground.y - 0.3F;
      double halfHeight = (top - bottom) * 0.5;
      double horizontalRadius = Math.max(
         Math.max(radius * 1.35F, Math.hypot(puff.x - this.ground.x, puff.z - this.ground.z) + puffRadius * 1.4F),
         widest + 0.8F
      );
      Vec3d boundCenter = new Vec3d(this.ground.x, (top + bottom) * 0.5, this.ground.z);
      double boundRadius = Math.sqrt(halfHeight * halfHeight + horizontalRadius * horizontalRadius);
      float column = this.grounded ? 1.4F * smooth(0.6F, 1.2F, tau) * tail(tau, 0.7F) : 0.0F;
      return new ShahedVolume.FireParameters(
         this.ground,
         dome,
         radius,
         density,
         tau < 0.0F ? 0.0 : exp(-tau / 0.28F),
         tau < 0.0F ? 0.0 : exp(-tau / 0.03F),
         puff,
         puffRadius,
         puffDensity,
         smooth(0.0F, 0.03F, tau) * exp(-tau / 0.6F),
         front,
         height,
         this.grounded ? surgeDensity(tau) : 0.0,
         width,
         this.grounded ? front + 2.5F * width : 0.0,
         tips,
         jets,
         column,
         smooth(1.0F, 2.2999997F, tau),
         this.wind,
         this.seed,
         this.ambient,
         this.grounded,
         thickness,
         0.18F + 0.3F * tau,
         0.4F + 0.6F * tau,
         boundCenter,
         boundRadius
      );
   }

   double surgeDensity(Vec3d point, double tau) {
      if (this.grounded && !(tau < 0.0) && !(tau >= 2.2999997F)) {
         double y = point.y - this.ground.y;
         double height = surgeHeight((float)tau);
         if (!(y < -0.05) && !(y >= height * 3.5)) {
            double dr = (Math.hypot(point.x - this.ground.x, point.z - this.ground.z) - surgeFrontRadius(tau))
               / surgeWidth(tau);
            if (dr >= 2.5) {
               return 0.0;
            }

            double nx = point.x * 0.16 + this.seed * 0.7;
            double nz = point.z * 0.16 + this.seed * 0.7;
            double ny = y * 0.3 - tau * 0.12 + this.seed * 0.7;
            double lump = noise3(nx, nz, ny) + (worley(nx, nz, ny) - 0.5) * 0.6;
            double front = Math.exp(-dr * dr) + 0.25 * (1.0 - ShahedTiming.smooth(-1.0, 0.0, dr));
            return surgeDensity((float)tau) * front * Math.exp(-Math.max(y, 0.0) / (height * (0.5 + lump))) * ShahedTiming.smooth(0.4, 0.8, lump + front * 0.1);
         } else {
            return 0.0;
         }
      } else {
         return 0.0;
      }
   }

   static double noise3(double x, double y, double z) {
      return ShahedNoiseAtlas.sample(x, y, z, 0);
   }

   static double worley(double x, double y, double z) {
      return ShahedNoiseAtlas.sample(x, y, z, 1);
   }

   private static float exp(float t) {
      return (float)Math.exp(t);
   }

   private static float rise(float t, float duration) {
      return 1.0F - exp(-t / duration);
   }

   private static float tail(float t, float duration) {
      return 1.0F - smooth(2.2999997F - duration, 2.2999997F, t);
   }

   private static float smooth(float a, float b, float x) {
      float t = Math.max(0.0F, Math.min(1.0F, (x - a) / (b - a)));
      return t * t * (3.0F - 2.0F * t);
   }

   record FireParameters(
      Vec3d crater,
      Vec3d domeCenter,
      double domeRadius,
      double domeDensity,
      double domeFire,
      double domeFlash,
      Vec3d puffCenter,
      double puffRadius,
      double puffDensity,
      double puffFire,
      double surgeFront,
      double surgeHeight,
      double surgeDensity,
      double surgeWidth,
      double surgeBoundRadius,
      Vec3d[] jetTips,
      double jetDensity,
      double column,
      double erode,
      Vec3d wind,
      double seed,
      double ambient,
      boolean grounded,
      double[] jetThickness,
      double jetRootRadius,
      double jetEndRadius,
      Vec3d boundCenter,
      double boundRadius
   ) {
   }
}
