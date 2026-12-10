package dev.wtfpolar.effects.pulse;

import net.minecraft.entity.Entity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.hit.HitResult.Type;
import net.minecraft.world.RaycastContext.FluidHandling;
import net.minecraft.world.RaycastContext.ShapeType;

record ShahedSurface(Vec3d origin, BlockPos block) {
   private static final double SEARCH_DEPTH = 12.0;

   static ShahedSurface find(ClientWorld level, Entity target, Vec3d feet, boolean onGround) {
      Vec3d start = onGround ? feet.add(0.0, 0.02, 0.0) : feet;
      Vec3d end = feet.subtract(0.0, onGround ? 0.1 : 12.0, 0.0);
      BlockHitResult hit = level.raycast(new RaycastContext(start, end, ShapeType.COLLIDER, FluidHandling.NONE, target));
      if (hit.getType() != Type.BLOCK) {
         return new ShahedSurface(feet, null);
      }

      Vec3d origin = onGround ? feet : new Vec3d(feet.x, hit.getPos().y, feet.z);
      return new ShahedSurface(origin, hit.getBlockPos());
   }
}
