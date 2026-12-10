package dev.wtfpolar.utils.aethereal;

import java.util.Objects;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventMoveInput;
import dev.wtfpolar.utils.annotation.IMinecraft;

public final class MovingUtil implements IMinecraft {
   public static boolean hasPlayerMovement() {
      if (mc.player == null || mc.player.input == null) return false;
      var movement = mc.player.input.getMovementInput();
      return movement.x != 0.0F || movement.y != 0.0F;
   }

   public static double[] calculateDirection(double distance) {
      if (mc.player == null || mc.player.input == null) return new double[]{0.0, 0.0};
      var movement = mc.player.input.getMovementInput();
      float forward = movement.y;
      float sideways = movement.x;
      float yaw = mc.player.getYaw();
      if (forward != 0.0F) {
         if (sideways > 0.0F) {
            yaw += forward > 0.0F ? -45.0F : 45.0F;
         } else if (sideways < 0.0F) {
            yaw += forward > 0.0F ? 45.0F : -45.0F;
         }

         sideways = 0.0F;
         forward = forward > 0.0F ? 1.0F : -1.0F;
      }

      double sinYaw = Math.sin(Math.toRadians((double)(yaw + 90.0F)));
      double cosYaw = Math.cos(Math.toRadians((double)(yaw + 90.0F)));
      double xMovement = (double)forward * distance * cosYaw + (double)sideways * distance * sinYaw;
      double zMovement = (double)forward * distance * sinYaw - (double)sideways * distance * cosYaw;
      return new double[]{xMovement, zMovement};
   }

   public static double getSpeedSqrt(Entity entity) {
      double dx = entity.getX() - entity.lastX;
      double dy = entity.getY() - entity.lastY;
      double dz = entity.getZ() - entity.lastZ;
      return Math.sqrt(dx * dx + dz * dz + dy * dy);
   }

   public static void setVelocity(double velocity) {
      double[] direction = calculateDirection(velocity);
      ((ClientPlayerEntity)Objects.requireNonNull(mc.player)).setVelocity(direction[0], mc.player.getVelocity().getY(), direction[1]);
   }

   public static void setVelocity(double velocity, double y) {
      double[] direction = calculateDirection(velocity);
      ((ClientPlayerEntity)Objects.requireNonNull(mc.player)).setVelocity(direction[0], y, direction[1]);
   }

   public static void setSpeed(double speed) {
      if (mc.player == null) return;
      if (hasPlayerMovement()) {
         setVelocity(speed, mc.player.getVelocity().getY());
      } else {
         mc.player.setVelocity(0.0, mc.player.getVelocity().getY(), 0.0);
      }
   }

   public static double getDegreesRelativeToView(Vec3d positionRelativeToPlayer, float yaw) {
      float optimalYaw = (float)Math.atan2(-positionRelativeToPlayer.x, positionRelativeToPlayer.z);
      double currentYaw = Math.toRadians((double)MathHelper.wrapDegrees(yaw));
      return Math.toDegrees(MathHelper.wrapDegrees((double)optimalYaw - currentYaw));
   }

   public static PlayerInput getDirectionalInputForDegrees(PlayerInput input, double dgs, float deadAngle) {
      boolean forwards = input.forward();
      boolean backwards = input.backward();
      boolean left = input.left();
      boolean right = input.right();
      if (dgs >= (double)(-90.0F + deadAngle) && dgs <= (double)(90.0F - deadAngle)) {
         forwards = true;
      } else if (dgs < (double)(-90.0F - deadAngle) || dgs > (double)(90.0F + deadAngle)) {
         backwards = true;
      }

      if (dgs >= (double)(0.0F + deadAngle) && dgs <= (double)(180.0F - deadAngle)) {
         right = true;
      } else if (dgs >= (double)(-180.0F + deadAngle) && dgs <= (double)(0.0F - deadAngle)) {
         left = true;
      }

      return new PlayerInput(forwards, backwards, left, right, input.jump(), input.sneak(), input.sprint());
   }

   public static void fixMovement(EventMoveInput event, float baseYaw, float targetYaw) {
      float forward = event.getForward();
      float strafe = event.getStrafe();
      if (forward == 0.0F && strafe == 0.0F) {
         return;
      }

      double intendedAngle = MathHelper.wrapDegrees(Math.toDegrees(direction(baseYaw, forward, strafe)));
      float bestForward = 0.0F;
      float bestStrafe = 0.0F;
      float smallestDifference = Float.MAX_VALUE;

      for (float testForward = 1.0F; testForward >= -1.0F; --testForward) {
         for (float testStrafe = 1.0F; testStrafe >= -1.0F; --testStrafe) {
            if (testForward != 0.0F || testStrafe != 0.0F) {
               double testAngle = MathHelper.wrapDegrees(Math.toDegrees(direction(targetYaw, testForward, testStrafe)));
               float difference = Math.abs(MathHelper.wrapDegrees((float)(intendedAngle - testAngle)));
               if (difference < smallestDifference - 0.001F) {
                  smallestDifference = difference;
                  bestForward = testForward;
                  bestStrafe = testStrafe;
               }
            }
         }
      }

      event.setForward(bestForward);
      event.setStrafe(bestStrafe);
   }

   public static void fixMovementFocus(EventMoveInput event, float targetYaw) {
      if (mc.player == null) return;
      fixMovement(event, targetYaw, mc.player.getYaw());
   }

   public static void fixMovementFree(EventMoveInput event, float silentYaw) {
      if (mc.player == null) return;
      fixMovement(event, mc.player.getYaw(), silentYaw);
   }

   public static void fixMovementFree(EventMoveInput event) {
      if (mc.player == null) return;
      fixMovement(event, mc.player.getYaw(), mc.player.getYaw());
   }

   public static float getActiveSilentYaw() {
      if (mc.player == null) return Float.NaN;
      if (dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE != null && dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE.isEnabled()
              && dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE.hasSilentRotation()) {
         return dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE.getSilentYaw();
      }
      return Float.NaN;
   }

   public static double direction(float rotationYaw, float moveForward, float moveStrafing) {
      if (moveForward < 0.0F) {
         rotationYaw += 180.0F;
      }

      float forward = 1.0F;
      if (moveForward < 0.0F) {
         forward = -0.5F;
      }

      if (moveForward > 0.0F) {
         forward = 0.5F;
      }

      if (moveStrafing > 0.0F) {
         rotationYaw -= 90.0F * forward;
      }

      if (moveStrafing < 0.0F) {
         rotationYaw += 90.0F * forward;
      }

      return Math.toRadians((double)rotationYaw);
   }

   public static PlayerInput getDirectionalInputForDegrees(PlayerInput input, double dgs) {
      return getDirectionalInputForDegrees(input, dgs, 20.0F);
   }

   public static float getdir() {
      if (mc.player == null) return -1.0F;
      boolean isr = mc.currentScreen == null && mc.options.rightKey.isPressed();
      boolean isl = mc.currentScreen == null && mc.options.leftKey.isPressed();
      boolean isf = mc.currentScreen == null && mc.options.forwardKey.isPressed();
      boolean isb = mc.currentScreen == null && mc.options.backKey.isPressed();
      float startfloat = mc.gameRenderer.getCamera().getYaw();
      if (mc.options.getPerspective() == net.minecraft.client.option.Perspective.THIRD_PERSON_FRONT) startfloat -= 180.0F;

      if (!isr && !isb && !isl && !isf) {
         return -1.0F;
      } else {
         if (isb) {
            startfloat -= 180.0F;
         }

         boolean willmove = (isb || isf) && (!isb || !isf);

         if (!willmove) {
            if (isl) {
               startfloat -= 90.0F;
            }
            if (isr) {
               startfloat += 90.0F;
            }
         } else if (startfloat == mc.gameRenderer.getCamera().getYaw()) {
            if (isl) {
               startfloat -= 45.0F;
            }
            if (isr) {
               startfloat += 45.0F;
            }
         } else {
            if (isl) {
               startfloat += 45.0F;
            }
            if (isr) {
               startfloat += 45.0F;
            }
         }

         if (!willmove) {
            willmove = (isl || isr) && (!isl || !isr);
         }

         return !willmove ? -1.0F : startfloat;
      }
   }

      private MovingUtil() {
      throw new UnsupportedOperationException("This is a utility class and cannot be instantiated");
   }
}
