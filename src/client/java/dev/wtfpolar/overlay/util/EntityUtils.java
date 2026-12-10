package dev.wtfpolar.overlay.util;

import dev.wtfpolar.overlay.module.combat.AttackAuraModule;
import dev.wtfpolar.overlay.module.combat.MaceHelperModule;
import dev.wtfpolar.overlay.util.MathUtils;
import dev.wtfpolar.overlay.MinecraftAccess;
import dev.wtfpolar.overlay.RotationAngles;
import dev.wtfpolar.overlay.RotationSpeed;
import dev.wtfpolar.overlay.module.misc.YTMODEModule;

import java.util.ArrayList;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.PaneBlock;
import net.minecraft.block.PointedDripstoneBlock;
import net.minecraft.block.SlabBlock;
import net.minecraft.block.StairsBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.NbtComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityPose;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.scoreboard.ReadableScoreboardScore;
import net.minecraft.scoreboard.ScoreboardObjective;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.world.BlockView;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

public final class EntityUtils implements MinecraftAccess {
   private EntityUtils() {
   }

   public static boolean isBlockVisible(BlockState blockState, BlockPos blockPos) {
      if (mc.player == null) {
         return false;
      } else {
         BlockPos blockPos2 = BlockPos.ofFloored(mc.player.getEyePos());
         if (!blockPos2.equals(blockPos) && (!mc.player.isInPose(EntityPose.SWIMMING) || !blockPos2.up().equals(blockPos))) {
            Block block = blockState.getBlock();
            return block instanceof FenceBlock
               || block instanceof FenceGateBlock
               || block instanceof WallBlock
               || block instanceof PaneBlock
               || block instanceof SlabBlock
               || block instanceof StairsBlock
               || block instanceof TrapdoorBlock
               || block instanceof PointedDripstoneBlock;
         } else {
            return true;
         }
      }
   }

   public static float getScoreboardHealth(LivingEntity livingEntity) {
      if (mc.world != null) {
         for (ScoreboardObjective scoreboardObjective : mc.world.getScoreboard().getObjectives()) {
            ReadableScoreboardScore score = mc.world.getScoreboard().getScore(livingEntity, scoreboardObjective);
            if (score != null) {
               return score.getScore();
            }
         }
      }

      return livingEntity.getHealth() + livingEntity.getAbsorptionAmount();
   }

   public static boolean isInReach(LivingEntity livingEntity, float value) {
      Box boundingBox = mc.player.getBoundingBox();
      Box box = livingEntity.getBoundingBox().stretch(value, 0.0, value);
      return boundingBox.intersects(box);
   }

   public static float scaledStep(float value, float value2, float value3, float value4) {
      return MathUtils.max3(value3, value4, Math.abs(value) * MathUtils.clampUnit(value2));
   }

   public static boolean raycastBlocks(Vec3d vec3d, Vec3d vec3d2) {
      return mc.world != null && mc.player != null ? BlockView.raycast(vec3d, vec3d2, null, (value, blockPos) -> {
         BlockState blockState = mc.world.getBlockState(blockPos);
         if (isBlockVisible(blockState, blockPos)) {
            return null;
         }

         VoxelShape collisionShape = blockState.getCollisionShape(mc.world, blockPos);
         return !collisionShape.isEmpty() && collisionShape.raycast(vec3d, vec3d2, blockPos) != null ? Boolean.FALSE : null;
      }, it -> Boolean.TRUE) : true;
   }

   private static boolean raycastBlocksTo(Vec3d vec3d, Vec3d vec3d2) {
      Vec3d vec3d3 = vec3d2.add(vec3d.subtract(vec3d2).normalize().multiply(0.05));
      return raycastBlocks(vec3d, vec3d3);
   }

   public static boolean isItem(ItemStack itemStack) {
      return itemStack.getItem() == Items.TOTEM_OF_UNDYING
         && !itemStack.getOrDefault(DataComponentTypes.CUSTOM_DATA, NbtComponent.DEFAULT)
            .copyNbt()
            .getCompoundOrEmpty("PublicBukkitValues")
            .getString("minecraft:don-item", "")
            .isEmpty();
   }

   public static float[] rotationTo(double amount, double amount2, double amount3, double amount4, double amount5, double amount6) {
      double[] doubleArray = new double[]{amount - amount4, amount2 - amount5, amount3 - amount6};
      doubleArray = new double[]{
         doubleArray[0], doubleArray[1], doubleArray[2], Math.sqrt(doubleArray[0] * doubleArray[0] + doubleArray[2] * doubleArray[2])
      };
      return new float[]{
         (float)Math.atan2(doubleArray[2], doubleArray[0]) * (float) (180.0 / Math.PI) - 90.0F,
         (float)Math.atan2(doubleArray[1], doubleArray[3]) * (float) (-180.0 / Math.PI)
      };
   }

   public static float getMax(RotationAngles rotationAngles, float value, float value2) {
      return mc.player == null
         ? 360.0F
         : Math.max(
            MouseSensitivity.gcd(),
            Math.abs(MathHelper.wrapDegrees(rotationAngles.getValue() - mc.player.getYaw()))
               / Math.max(1.0F, MathUtils.randomMixed(value, value2))
         );
   }

   public static boolean isTouching(LivingEntity livingEntity) {
      return isInReach(livingEntity, 0.0F);
   }

   public static boolean rayIntersectsBox(Vec3d vec3d, Vec3d vec3d2, Box box, double amount) {
      double amount2 = 0.0;
      double amount3 = amount;
      double amount4 = vec3d.x;
      double amount5 = vec3d.y;
      double amount6 = vec3d.z;

      for (int index = 0; index < 3; index++) {
         double amount7 = index == 0 ? vec3d2.x : (index == 1 ? vec3d2.y : vec3d2.z);
         double amount8 = index == 0 ? amount4 : (index == 1 ? amount5 : amount6);
         double amount9 = index == 0 ? box.minX : (index == 1 ? box.minY : box.minZ);
         double amount10 = index == 0 ? box.maxX : (index == 1 ? box.maxY : box.maxZ);
         if (Math.abs(amount7) < 1.0E-9) {
            if (amount8 < amount9 || amount8 > amount10) {
               return false;
            }
         } else {
            double amount11 = 1.0 / amount7;
            double amount12 = (amount9 - amount8) * amount11;
            double amount13 = (amount10 - amount8) * amount11;
            if (amount12 > amount13) {
               double amount14 = amount12;
               amount12 = amount13;
               amount13 = amount14;
            }

            amount2 = Math.max(amount2, amount12);
            amount3 = Math.min(amount3, amount13);
            if (amount2 > amount3) {
               return false;
            }
         }
      }

      return amount3 >= 0.0 && amount2 <= amount;
   }

   public static float max2(float value, float value2) {
      return Math.max(MouseSensitivity.gcd(), MouseSensitivity.applyGcd(MathUtils.randomMixed(value, value2)));
   }

   public static float getMax2(RotationAngles rotationAngles, float value, float value2) {
      return mc.player == null
         ? 360.0F
         : Math.max(
            MouseSensitivity.gcd(),
            Math.abs(rotationAngles.getValue2() - mc.player.getPitch()) / Math.max(1.0F, MathUtils.randomMixed(value, value2))
         );
   }

   public static boolean isLookingAt(Entity entity, double amount, float value, float value2) {
      if (entity != null && mc.player != null) {
         Vec3d eyePos = mc.player.getEyePos();
         return entity.getBoundingBox().expand(entity.getTargetingMargin()).contains(eyePos)
            || entity.getBoundingBox()
               .expand(entity.getTargetingMargin())
               .raycast(eyePos, eyePos.add(directionFromRotation(value, value2).multiply(amount)))
               .isPresent();
      } else {
         return false;
      }
   }

   public static String healthText(LivingEntity livingEntity) {
      if (YTMODEModule.getInstance().isEnabled() && livingEntity.isInvisible()) {
         return "1000";
      } else {
         return Math.round(getScoreboardHealth(livingEntity)) == 1000 ? "?" : String.valueOf(Math.round(getScoreboardHealth(livingEntity)));
      }
   }

   public static float max3(int count, int count2) {
      return Math.max(1, Math.round((float)MathUtils.getNextLong(count, count2))) * MouseSensitivity.gcd();
   }

   public static float getAtan2(double amount, double amount2, double amount3) {
      return (float)Math.atan2(amount2, Math.sqrt(amount * amount + amount3 * amount3)) * (float) (-180.0 / Math.PI);
   }

   public static float lerp2(Entity entity, float value, float value2, float value3) {
      return MathUtils.lerp(
         value, value2, MathUtils.clampUnit((float)(distanceToBox(entity) / Math.max(0.01F, value3)))
      );
   }

   public static boolean canSee(LivingEntity livingEntity, double amount) {
      if (mc.player != null && mc.world != null && livingEntity != null) {
         Vec3d eyePos = mc.player.getEyePos();
         Box box = livingEntity.getBoundingBox().expand(livingEntity.getTargetingMargin());
         if (box.contains(eyePos)) {
            return true;
         }

         Vec3d vec3d = box.raycast(
               eyePos, eyePos.add(directionFromRotation(mc.player.getYaw(), mc.player.getPitch()).multiply(amount))
            )
            .orElse(null);
         return vec3d != null && raycastBlocksTo(eyePos, vec3d);
      } else {
         return true;
      }
   }

   public static RotationSpeed rotationSpeed(RotationAngles rotationAngles, float value, float value2, float value3, float value4) {
      return new RotationSpeed(
         MouseSensitivity.applyGcd(getMax(rotationAngles, value, value2)),
         MouseSensitivity.applyGcd(getMax2(rotationAngles, value, value2)),
         value3,
         value4
      );
   }

   public static Vec3d directionFromRotation(float value, float value2) {
      float value3 = -value * (float) (Math.PI / 180.0) - (float) Math.PI;
      float value4 = -value2 * (float) (Math.PI / 180.0);
      return new Vec3d(
         (float)Math.sin(value3) * -((float)Math.cos(value4)),
         (float)Math.sin(value4),
         (float)Math.cos(value3) * -((float)Math.cos(value4))
      );
   }

   public static boolean raycastCollider(Vec3d vec3d, Vec3d vec3d2) {
      return mc.world != null && mc.player != null
         ? mc.world.raycast(new RaycastContext(vec3d, vec3d2, ShapeType.COLLIDER, FluidHandling.NONE, mc.player)).getType()
            == Type.MISS
         : true;
   }

   public static float getAtan22(double amount, double amount2) {
      return (float)Math.atan2(amount2, amount);
   }

   public static float[] rotationBetween(Vec3d vec3d, Vec3d vec3d2) {
      double[] doubleArray = new double[]{
         vec3d.getX() - vec3d2.getX(), vec3d.getY() - vec3d2.getY(), vec3d.getZ() - vec3d2.getZ()
      };
      doubleArray = new double[]{doubleArray[0], doubleArray[1], doubleArray[2], Math.sqrt(doubleArray[0] * doubleArray[0] + doubleArray[2] * doubleArray[2])};
      return new float[]{
         (float)Math.atan2(doubleArray[2], doubleArray[0]) * (float) (180.0 / Math.PI) - 90.0F,
         (float)Math.atan2(doubleArray[1], doubleArray[3]) * (float) (-180.0 / Math.PI)
      };
   }

   public static RotationAngles auraRotation(RotationAngles rotationAngles) {
      AttackAuraModule attackAuraModule = AttackAuraModule.getInstance();
      if (!attackAuraModule.isEnabled() || attackAuraModule.getTarget() == null || !attackAuraModule.multiChoiceSetting.isSelected("Неполноценные")) {
         return rotationAngles;
      }

      if (mc.player == null || mc.world == null) {
         return rotationAngles;
      }

      if (!MaceHelperModule.getInstance().isActive() && !attackAuraModule.isSilent()) {
         LivingEntity livingEntity = attackAuraModule.getTarget();
         Vec3d vec3d = mc.player.getEyePos();
         Box boundingBox = livingEntity.getBoundingBox();
         double amount = attackAuraModule.getRange();
         Vec3d vec3d2 = boundingBox.raycast(
               vec3d, vec3d.add(directionFromRotation(rotationAngles.getValue(), rotationAngles.getValue2()).normalize().multiply(amount + 1.0))
            )
            .orElse(null);
         if (vec3d2 != null && !raycastBlocksTo(vec3d, vec3d2)) {
            ArrayList<Vec3d> arrayList = new ArrayList<>();
            Vec3d vec3d3 = Vec3d.ZERO;

            for (int index = 0; index <= 8; index++) {
               for (int index2 = 0; index2 <= 8; index2++) {
                  for (int index3 = 0; index3 <= 8; index3++) {
                     if (index == 0 || index == 8 || index2 == 0 || index2 == 8 || index3 == 0 || index3 == 8) {
                        Vec3d vec3d4 = new Vec3d(
                           MathHelper.lerp(index / 8.0, boundingBox.minX, boundingBox.maxX),
                           MathHelper.lerp(index2 / 8.0, boundingBox.minY, boundingBox.maxY),
                           MathHelper.lerp(index3 / 8.0, boundingBox.minZ, boundingBox.maxZ)
                        );
                        if (!(vec3d.squaredDistanceTo(vec3d4) > amount * amount) && raycastBlocksTo(vec3d, vec3d4)) {
                           arrayList.add(vec3d4);
                           vec3d3 = vec3d3.add(vec3d4);
                        }
                     }
                  }
               }
            }

            if (arrayList.isEmpty()) {
               return rotationAngles;
            }

            Vec3d vec3d5 = vec3d3.multiply(1.0 / arrayList.size());
            Vec3d vec3d6 = arrayList.get(0);

            for (Vec3d vec3d7 : arrayList) {
               if (vec3d7.squaredDistanceTo(vec3d5) < vec3d6.squaredDistanceTo(vec3d5)) {
                  vec3d6 = vec3d7;
               }
            }

            float[] floatArray = rotationBetween(vec3d6, vec3d);
            return new RotationAngles(floatArray[0], floatArray[1]);
         } else {
            return rotationAngles;
         }
      } else {
         return rotationAngles;
      }
   }

   public static double distanceToBox(Entity entity) {
      if (entity != null && mc.player != null) {
         Vec3d eyePos = mc.player.getEyePos();
         Box boundingBox = entity.getBoundingBox();
         double amount = Math.max(Math.max(boundingBox.minX - eyePos.x, eyePos.x - boundingBox.maxX), 0.0);
         double amount2 = Math.max(Math.max(boundingBox.minY - eyePos.y, eyePos.y - boundingBox.maxY), 0.0);
         double amount3 = Math.max(Math.max(boundingBox.minZ - eyePos.z, eyePos.z - boundingBox.maxZ), 0.0);
         return Math.sqrt(amount * amount + amount2 * amount2 + amount3 * amount3);
      } else {
         return Double.MAX_VALUE;
      }
   }

   public static double distanceToEyes(LivingEntity livingEntity) {
      if (livingEntity != null && mc.player != null) {
         Vec3d eyePos = mc.player.getEyePos();
         Vec3d vec3d = livingEntity.getEntityPos()
            .add(0.0, MathHelper.clamp(eyePos.y - livingEntity.getY(), 0.0, livingEntity.getHeight() * 0.8), 0.0)
            .subtract(eyePos);
         float wrapDegrees3 = MathHelper.wrapDegrees((float)Math.toDegrees(Math.atan2(-vec3d.x, vec3d.z)) - RotationAngles.wrapDegrees2());
         float toDegrees2 = (float)(-Math.toDegrees(Math.atan2(vec3d.y, Math.hypot(vec3d.x, vec3d.z)))) - RotationAngles.getPerspective2();
         return Math.sqrt(wrapDegrees3 * wrapDegrees3 + toDegrees2 * toDegrees2);
      } else {
         return 0.0;
      }
   }
}
