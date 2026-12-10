package dev.wtfpolar.module.impl.combat.aura.spookytime;



import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class TimedAuraRotation implements dev.wtfpolar.utils.annotation.IMinecraft {
   private float snapCharge;
   private float heldYaw;
   private float heldPitch;
   private long aimHoldStartedAt;
   private long aimHoldDuration;
   private float yawVelocity;
   private float pitchVelocity;
   private float maxTurnSpeed;
   private float turnAngleScale;
   private float maxAcceleration;
   private float yawPitchCoupling;
   private float deadZoneAngle;
   private long lastProfileChangeAt;
   private long profileDuration;
   private long rotationStartedAt;
   private long onTargetSince;
   private float onTargetDamping;
   private float aimHeightRatio;
   private float aimOffsetX;
   private float aimOffsetZ;

   public void update(LivingEntity target, boolean canAttack, float attackRange) {
      if (target != null && mc.player != null && mc.world != null) {
         var attackAuraModule = dev.wtfpolar.module.impl.combat.AttackAura.get();
         long now = System.currentTimeMillis();
         boolean maceMode = SpookyTimeCombat.maceActive() || false && !mc.player.isOnGround();
         if (this.rotationStartedAt == 0L) {
            this.rotationStartedAt = now;
         }

         if (this.aimHeightRatio == 0.0F) {
            this.aimHeightRatio = SpookyTimeMath.randomFloat(0.24F, 0.72F);
         }

         if (now - this.lastProfileChangeAt > this.profileDuration) {
            this.lastProfileChangeAt = now;
            this.profileDuration = (long)SpookyTimeMath.randomFloat(25.0F, 50.0F);
            this.maxTurnSpeed = SpookyTimeMath.randomFloat(142.0F, 200.0F);
            this.turnAngleScale = SpookyTimeMath.randomFloat(34.0F, 54.0F);
            this.maxAcceleration = SpookyTimeMath.randomFloat(7.0F, 14.0F);
            this.yawPitchCoupling = SpookyTimeMath.randomFloat(0.04F, 0.12F) * (ThreadLocalRandom.current().nextBoolean() ? 1.0F : -1.0F);
            this.deadZoneAngle = SpookyTimeMath.randomFloat(0.4F, 0.9F);
         }

         Vec3d cameraPosition = mc.player.getCameraPosVec(mc.getRenderTickCounter().getTickProgress(false));
         boolean occludedTarget = false
            && !SpookyTimeGeometry.hasLineOfSight(cameraPosition, target.getBoundingBox().getCenter())
            && SpookyTimeGeometry.hasClearPath(cameraPosition, target.getBoundingBox().getCenter());
         Vec3d aimDirection = this.selectAimPoint(
               target,
               maceMode ? 1.0 : this.aimHeightRatio,
               !maceMode && !occludedTarget ? this.aimOffsetX : 0.0,
               0.0,
               !maceMode && !occludedTarget ? this.aimOffsetZ : 0.0
            )
            .subtract(cameraPosition)
            .normalize();
         float targetYaw = (float)Math.toDegrees(Math.atan2(-aimDirection.x, aimDirection.z));
         float targetPitch = (float)MathHelper.clamp(-Math.toDegrees(Math.atan2(aimDirection.y, Math.hypot(aimDirection.x, aimDirection.z))), -90.0, 90.0);
         float yaw = mc.player.getYaw();
         float pitch = mc.player.getPitch();
         boolean snapTriggered = false;
         if (canAttack && SpookyTimeGeometry.distanceToTarget(target) < attackRange) {
            this.snapCharge = SpookyTimeMath.randomFloat(1.9F, 2.3F);
            this.aimHoldStartedAt = now;
            this.aimHoldDuration = (long)ThreadLocalRandom.current().nextDouble(200.0, 250.0);
            this.aimHeightRatio = SpookyTimeMath.randomFloat(0.54F, 0.72F);
            this.aimOffsetX = SpookyTimeMath.randomFloat(-0.12F, 0.12F);
            this.aimOffsetZ = SpookyTimeMath.randomFloat(-0.12F, 0.12F);
         }

         if (this.snapCharge > SpookyTimeMath.randomFloat(0.43F, 0.75F)) {
            snapTriggered = true;
            this.snapCharge = SpookyTimeMath.randomFloat(0.13F, 0.25F);
         }

         if (snapTriggered) {
            this.heldYaw = targetYaw;
            this.heldPitch = targetPitch;
         } else if (now - this.aimHoldStartedAt < this.aimHoldDuration) {
            targetYaw = this.heldYaw;
            targetPitch = this.heldPitch;
         }

         if (SpookyTimeGeometry.intersectsRay(
            mc.player.getEyePos(), new RotationAngles(yaw, pitch).toDirection(), target.getBoundingBox(), attackRange + 1.0
         )) {
            if (this.onTargetSince == 0L) {
               this.onTargetSince = now;
            }
         } else {
            this.onTargetSince = 0L;
         }

         float dampingProgress = MathHelper.clamp(((float)(this.onTargetSince == 0L ? 0L : now - this.onTargetSince) - 250.0F) / 300.0F, 0.0F, 1.0F);
         if (dampingProgress >= this.onTargetDamping) {
            this.onTargetDamping = dampingProgress;
         } else {
            this.onTargetDamping = this.onTargetDamping + (dampingProgress - this.onTargetDamping) * 4.0F;
         }

         float yawDelta = MathHelper.wrapDegrees(targetYaw - yaw);
         float pitchDelta = targetPitch - pitch;
         float angleDistance = (float)Math.hypot(yawDelta, pitchDelta);
         float desiredTurnSpeed = this.maxTurnSpeed
            * SpookyTimeMath.clampUnit(angleDistance / this.turnAngleScale)
            * MathHelper.lerp(MathHelper.clamp((float)(now - this.rotationStartedAt) / 220.0F, 0.0F, 1.0F), 0.78F, 1.0F)
            * (1.0F - SpookyTimeMath.clampUnit(this.onTargetDamping) * (maceMode ? 0.35F : 1.0F))
            * (snapTriggered ? 1.25F : 1.0F)
            * (maceMode ? 3.2F : 1.0F)
            * (mc.player.handSwingTicks > SpookyTimeMath.randomFloat(0.2F, 0.4F) && !maceMode ? 0.5F : 1.0F);
         float accelerationLimit = this.maxAcceleration * (snapTriggered ? 4.0F : 1.0F) * (maceMode ? 2.6F : 1.0F);
         this.yawVelocity = this.yawVelocity
            + MathHelper.clamp(
               desiredTurnSpeed * (angleDistance < 0.001F ? 0.0F : yawDelta / angleDistance) * 1.25F / (SpookyTimeGeometry.intersectsPlayer(target) ? 2.0F : 1.0F)
                  - this.yawVelocity,
               -accelerationLimit * (maceMode ? 0.6F : 1.2F),
               accelerationLimit * (maceMode ? 0.6F : 1.2F)
            );
         this.pitchVelocity = this.pitchVelocity
            + MathHelper.clamp(
               desiredTurnSpeed * (angleDistance < 0.001F ? 0.0F : pitchDelta / angleDistance) + this.yawVelocity * this.yawPitchCoupling - this.pitchVelocity,
               -accelerationLimit * 0.68F,
               accelerationLimit * 0.68F
            );
         this.yawVelocity = MathHelper.clamp(this.yawVelocity, -Math.abs(yawDelta), Math.abs(yawDelta));
         this.pitchVelocity = MathHelper.clamp(
            this.pitchVelocity,
            -Math.abs(pitchDelta) - Math.abs(this.yawVelocity * this.yawPitchCoupling),
            Math.abs(pitchDelta) + Math.abs(this.yawVelocity * this.yawPitchCoupling)
         );
         if (angleDistance < this.deadZoneAngle) {
            this.yawVelocity = this.pitchVelocity = 0.0F;
         }

         RotationManager.getInstance()
            .rotate(
               new RotationAngles(targetYaw, targetPitch),
               new RotationSpeed(
                  Math.min(
                        Math.abs(this.yawVelocity),
                        SpookyTimeGeometry.computeYawStep(new RotationAngles(targetYaw, targetPitch), maceMode ? 0.6F : 1.0F, maceMode ? 1.0F : 1.5F)
                     )
                     * (maceMode ? 3.4F : 1.0F),
                  Math.min(
                        Math.abs(this.pitchVelocity),
                        SpookyTimeGeometry.computePitchStep(new RotationAngles(targetYaw, targetPitch), maceMode ? 1.0F : 2.5F, maceMode ? 1.8F : 4.0F)
                     )
                     * (maceMode ? 3.4F : 1.0F),
                  25.0F,
                  25.0F
               ),
               RotationManager.ReturnMode.Empty
            );
      }
   }

   public void reset() {
      this.snapCharge = 0.0F;
      this.heldYaw = this.heldPitch = 0.0F;
      this.aimHoldStartedAt = this.aimHoldDuration = 0L;
      this.yawVelocity = this.pitchVelocity = 0.0F;
      this.lastProfileChangeAt = this.profileDuration = 0L;
      this.rotationStartedAt = 0L;
      this.onTargetSince = 0L;
      this.onTargetDamping = 0.0F;
      this.aimHeightRatio = 0.0F;
      this.aimOffsetX = this.aimOffsetZ = 0.0F;
   }

   private Vec3d selectAimPoint(LivingEntity target, double heightRatio, double offsetX, double offsetY, double offsetZ) {
      return target.getEntityPos()
         .add(
            offsetX, MathHelper.clamp(target.getHeight() * heightRatio + offsetY, 0.1, Math.max(0.1, target.getHeight() - 0.1)), offsetZ
         );
   }
}
