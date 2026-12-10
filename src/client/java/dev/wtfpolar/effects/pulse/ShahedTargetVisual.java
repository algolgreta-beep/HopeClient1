package dev.wtfpolar.effects.pulse;

import net.minecraft.client.render.entity.state.BipedEntityRenderState;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.EntityPose;
import net.minecraft.client.util.math.MatrixStack;

record ShahedTargetVisual(
   EntitySnapshot snapshot,
   Vec3d initialFeet,
   Vec3d retreat,
   float eyeHeight,
   double approachYaw,
   float bodyYaw,
   float headYaw,
   float headPitch,
   float stride
) {
   static ShahedTargetVisual create(EntitySnapshot snapshot, Vec3d initialFeet, ShahedFlight flight, float eyeHeight) {
      LivingEntityRenderState state = snapshot.state();
      state.pose = EntityPose.STANDING;
      state.usingRiptide = false;
      if (state instanceof BipedEntityRenderState humanoid) {
         humanoid.isInSneakingPose = false;
         humanoid.isGliding = false;
         humanoid.isSwimming = false;
         humanoid.leaningPitch = 0.0F;
         humanoid.hasVehicle = false;
      }

      double approachYaw = ShahedTargetPose.yawOf(flight.approachStart().subtract(initialFeet), state.bodyYaw);
      return new ShahedTargetVisual(
         snapshot, initialFeet, flight.retreatDirection(), eyeHeight, approachYaw, state.bodyYaw, state.relativeHeadYaw, state.pitch, state.limbSwingAnimationProgress
      );
   }

   void submit(EffectRenderContext context, Vec3d offset, ShahedFlight.Frame aircraft, long elapsedNanos) {
      if (ShahedTargetPose.visible(elapsedNanos)) {
         ShahedTargetPose pose = this.poseAt(aircraft, elapsedNanos);
         this.submitAt(context, offset, pose.feet(), pose.bodyYaw(), pose.headYaw(), pose.headPitch(), pose.stride(), pose.walkAmount());
      }
   }

   private void submitAt(
      EffectRenderContext context, Vec3d offset, Vec3d feet, float bodyYaw, float headYaw, float headPitch, float stride, float walkAmount
   ) {
      LivingEntityRenderState state = this.snapshot.state();
      state.bodyYaw = bodyYaw;
      state.relativeHeadYaw = headYaw;
      state.pitch = headPitch;
      state.limbSwingAnimationProgress = stride;
      state.limbSwingAmplitude = walkAmount;
      MatrixStack poses = context.poseStack();
      feet = offset.add(feet);
      poses.push();

      try {
         poses.translate(feet.x, feet.y, feet.z);
         context.submitEntity(this.snapshot);
      } finally {
         poses.pop();
      }
   }

   ShahedTargetPose poseAt(ShahedFlight.Frame aircraft, long elapsedNanos) {
      return ShahedTargetPose.sample(
         elapsedNanos,
         aircraft.position(),
         this.initialFeet,
         this.retreat,
         this.eyeHeight,
         this.approachYaw,
         this.bodyYaw,
         this.headYaw,
         this.headPitch,
         this.stride
      );
   }
}
