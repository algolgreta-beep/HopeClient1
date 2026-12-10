package dev.wtfpolar.overlay;

import net.minecraft.client.option.Perspective;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class RotationAngles implements MinecraftAccess {
   private final float value;
   private final float value2;

   public float getValue() {
      return this.value;
   }

   public RotationAngles(float value3, float value4) {
      this.value = value3;
      this.value2 = value4;
   }

   public Vec3d toLookVector() {
      float value3 = this.value2 * (float) (Math.PI / 180.0);
      float value4 = -this.value * (float) (Math.PI / 180.0);
      float value5 = MathHelper.cos(value4);
      float value6 = MathHelper.sin(value4);
      float value7 = MathHelper.cos(value3);
      float value8 = MathHelper.sin(value3);
      return new Vec3d(value6 * value7, -value8, value5 * value7);
   }

   public static float getPerspective2() {
      return (mc.options.getPerspective() == Perspective.THIRD_PERSON_FRONT ? -1 : 1) * mc.gameRenderer.getCamera().getPitch();
   }

   public float getValue2() {
      return this.value2;
   }

   public static float wrapDegrees2() {
      return MathHelper.wrapDegrees(
         mc.gameRenderer.getCamera().getYaw() + (mc.options.getPerspective() == Perspective.THIRD_PERSON_FRONT ? 180 : 0)
      );
   }
}
