package dev.wtfpolar.effects.pulse;

import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.EntityPose;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.render.entity.EntityRenderManager;
import org.joml.Quaternionf;

record EntityVisual(EffectMode mode, EntitySnapshot snapshot, Vec3d origin, float height, double yaw, long startedAtNanos) {
   static EntityVisual capture(EntityRenderManager dispatcher, LivingEntity target, Vec3d position, EffectMode mode, long startedAtNanos) {
      boolean usesModel = switch (mode) {
         case SPIRIT, BURN, FREEZE, SINGULARITY, KNEEL, KNOCKOUT, THROW, TELEKINESIS -> true;
         default -> false;
      };
      if (!usesModel) {
         return null;
      }

      EntitySnapshot snapshot = captureModel(dispatcher, target);
      return snapshot == null ? null : new EntityVisual(mode, snapshot, position, target.getHeight(), Math.toRadians(target.getYaw()), startedAtNanos);
   }

   static EntitySnapshot captureModel(EntityRenderManager dispatcher, LivingEntity target) {
      if (target.isInvisible()) {
         return null;
      }

      EntitySnapshot snapshot = GameCompat.capture(dispatcher, target);
      if (snapshot == null) {
         return null;
      }

      LivingEntityRenderState state = snapshot.state();
      state.deathTime = 0.0F;
      state.limbSwingAmplitude = 0.0F;
      state.hurt = false;
      state.onFire = false;
      state.displayName = null;
      if (state.pose == EntityPose.DYING) {
         state.pose = EntityPose.STANDING;
      }

      return snapshot;
   }

   void submit(EffectRenderContext context, Vec3d camera, long now) {
      long elapsed = now - this.startedAtNanos;
      if (elapsed >= 0L && elapsed < this.mode.durationNanos) {
         double t = (double)elapsed / this.mode.durationNanos;
         double dx = 0.0;
         double lift = 0.0;
         double dz = 0.0;
         double pitch = 0.0;
         double roll = 0.0;
         double spin = 0.0;
         double scale = 1.0 - ShahedTiming.smooth(0.78, 1.0, t);
         switch (this.mode) {
            case SPIRIT:
               lift = 3.5 * t;
               break;
            case BURN:
               scale = 1.0 - ShahedTiming.smooth(0.25, 1.0, t);
               break;
            case FREEZE:
               scale = 1.0 - ShahedTiming.smooth(0.9, 1.0, t);
               break;
            case SINGULARITY:
               lift = this.height * 0.45 * t;
               spin = 520.0 * t * t;
               scale = 1.0 - ShahedTiming.smooth(0.15, 0.95, t);
               break;
            case KNEEL:
               double drop = ShahedTiming.smooth(0.0, 0.62, t);
               lift = -this.height * 0.18 * drop;
               pitch = 53.0 * drop;
               break;
            case KNOCKOUT:
               roll = -88.0 * ShahedTiming.smooth(0.0, 0.55, t);
               break;
            case THROW:
               double distance = 3.6 * t;
               dx = Math.sin(this.yaw) * distance;
               dz = -Math.cos(this.yaw) * distance;
               lift = 1.7 * Math.sin(Math.PI * t);
               pitch = -280.0 * t;
               break;
            case TELEKINESIS:
               lift = 2.7 * Math.sin(Math.PI * t);
               pitch = 35.0 * Math.sin(Math.PI * t);
               spin = 180.0 * t;
               break;
            default:
               return;
         }

         if (!(scale <= 0.001)) {
            double hinge = switch (this.mode) {
               case KNEEL -> this.height * 0.3;
               case KNOCKOUT -> 0.0;
               default -> this.height * 0.5;
            };
            MatrixStack poses = context.poseStack();
            poses.push();

            try {
               poses.translate(
                  this.origin.x - camera.x + dx,
                  this.origin.y - camera.y + lift + hinge,
                  this.origin.z - camera.z + dz
               );
               Quaternionf rotation = new Quaternionf()
                  .rotationY((float)(Math.toRadians(spin) - this.yaw))
                  .rotateX((float)Math.toRadians(pitch))
                  .rotateZ((float)Math.toRadians(roll))
                  .rotateY((float)this.yaw);
               poses.multiply(rotation, 0.0F, 0.0F, 0.0F);
               poses.scale((float)scale, (float)scale, (float)scale);
               poses.translate(0.0, -hinge, 0.0);
               context.submitEntity(this.snapshot);
            } finally {
               poses.pop();
            }
         }
      }
   }
}
