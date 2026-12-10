package dev.wtfpolar.module.impl.combat.aura.spookytime;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.*;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.*;
import net.minecraft.util.hit.HitResult.Type;
public final class SpookyTimeGeometry implements dev.wtfpolar.utils.annotation.IMinecraft {
   public static float computeYawStep(RotationAngles angles, float minDivisor, float maxDivisor) {
      return mc.player == null
         ? 360.0F
         : Math.max(
            SpookyTimeMath.mouseSensitivityStep(),
            Math.abs(MathHelper.wrapDegrees(angles.getYaw() - mc.player.getYaw()))
               / Math.max(1.0F, SpookyTimeMath.mixedRandomFloat(minDivisor, maxDivisor))
         );
   }
   public static boolean intersectsRay(Vec3d vec3d, Vec3d vec3d2, Box box, double maxDistance) {
      double entryDistance = 0.0;
      double exitDistance = maxDistance;
      double originX = vec3d.x;
      double originY = vec3d.y;
      double originZ = vec3d.z;

      for (int index = 0; index < 3; index++) {
         double directionComponent = index == 0 ? vec3d2.x : (index == 1 ? vec3d2.y : vec3d2.z);
         double originComponent = index == 0 ? originX : (index == 1 ? originY : originZ);
         double boxMin = index == 0 ? box.minX : (index == 1 ? box.minY : box.minZ);
         double boxMax = index == 0 ? box.maxX : (index == 1 ? box.maxY : box.maxZ);
         if (Math.abs(directionComponent) < 1.0E-9) {
            if (originComponent < boxMin || originComponent > boxMax) {
               return false;
            }
         } else {
            double inverseDirection = 1.0 / directionComponent;
            double nearDistance = (boxMin - originComponent) * inverseDirection;
            double farDistance = (boxMax - originComponent) * inverseDirection;
            if (nearDistance > farDistance) {
               double swappedDistance = nearDistance;
               nearDistance = farDistance;
               farDistance = swappedDistance;
            }

            entryDistance = Math.max(entryDistance, nearDistance);
            exitDistance = Math.min(exitDistance, farDistance);
            if (entryDistance > exitDistance) {
               return false;
            }
         }
      }

      return exitDistance >= 0.0 && entryDistance <= maxDistance;
   }
   public static float computePitchStep(RotationAngles angles, float minDivisor, float maxDivisor) {
      return mc.player == null
         ? 360.0F
         : Math.max(
            SpookyTimeMath.mouseSensitivityStep(),
            Math.abs(angles.getPitch() - mc.player.getPitch()) / Math.max(1.0F, SpookyTimeMath.mixedRandomFloat(minDivisor, maxDivisor))
         );
   }
   public static Vec3d directionFromAngles(float yaw, float pitch) {
      float yawRadians = -yaw * (float) (Math.PI / 180.0) - (float) Math.PI;
      float pitchRadians = -pitch * (float) (Math.PI / 180.0);
      return new Vec3d(
         (float)Math.sin(yawRadians) * -((float)Math.cos(pitchRadians)),
         (float)Math.sin(pitchRadians),
         (float)Math.cos(yawRadians) * -((float)Math.cos(pitchRadians))
      );
   }
   public static boolean hasLineOfSight(Vec3d vec3d, Vec3d vec3d2) {
      return mc.world != null && mc.player != null
         ? mc.world.raycast(new RaycastContext(vec3d, vec3d2, ShapeType.COLLIDER, FluidHandling.NONE, mc.player)).getType()
            == Type.MISS
         : true;
   }
   public static float[] anglesBetween(Vec3d vec3d, Vec3d vec3d2) {
      double[] doubleArray = new double[]{
         vec3d.getX() - vec3d2.getX(), vec3d.getY() - vec3d2.getY(), vec3d.getZ() - vec3d2.getZ()
      };
      doubleArray = new double[]{doubleArray[0], doubleArray[1], doubleArray[2], Math.sqrt(doubleArray[0] * doubleArray[0] + doubleArray[2] * doubleArray[2])};
      return new float[]{
         (float)Math.atan2(doubleArray[2], doubleArray[0]) * (float) (180.0 / Math.PI) - 90.0F,
         (float)Math.atan2(doubleArray[1], doubleArray[3]) * (float) (-180.0 / Math.PI)
      };
   }
 public static boolean intersectsPlayer(LivingEntity entity){return mc.player.getBoundingBox().intersects(entity.getBoundingBox());}
 public static boolean hasClearPath(Vec3d a, Vec3d b){return hasLineOfSight(a,b);}
 public static double distanceToTarget(LivingEntity entity){return dev.wtfpolar.utils.aura.AuraUtil.getStrictDistance(entity);}

}
