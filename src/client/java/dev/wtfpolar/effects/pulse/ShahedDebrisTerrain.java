package dev.wtfpolar.effects.pulse;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.client.world.ClientWorld;

final class ShahedDebrisTerrain implements ShahedDebris.Terrain {
   private final Vec3d origin;
   private final Function<BlockPos, List<Box>> readBoxes;
   private final int minY;
   private final int maxY;
   private final Map<Long, List<Box>> shapes = new HashMap<>();

   ShahedDebrisTerrain(ClientWorld level, Vec3d origin) {
      this(origin, level.getBottomY(), level.getTopYInclusive(), pos -> level.getBlockState(pos).getCollisionShape(level, pos).getBoundingBoxes());
   }

   ShahedDebrisTerrain(Vec3d origin, Function<BlockPos, List<Box>> readBoxes) {
      this(origin, Integer.MIN_VALUE, Integer.MAX_VALUE, readBoxes);
   }

   ShahedDebrisTerrain(Vec3d origin, int minY, int maxY, Function<BlockPos, List<Box>> readBoxes) {
      this.origin = origin;
      this.minY = minY;
      this.maxY = maxY;
      this.readBoxes = readBoxes;
   }

   @Override
   public double floor(double x, double z, double top, double bottom) {
      if (top <= bottom) {
         return Double.NEGATIVE_INFINITY;
      }

      double wx = x + this.origin.x;
      double wz = z + this.origin.z;
      int bx = MathHelper.floor(wx);
      int bz = MathHelper.floor(wz);
      double localX = wx - bx;
      double localZ = wz - bz;
      double upper = top + this.origin.y;
      double lower = bottom + this.origin.y;
      double highest = Double.NEGATIVE_INFINITY;
      int last = Math.max(this.minY, MathHelper.floor(lower) - 1);

      for (int y = Math.min(this.maxY, MathHelper.floor(upper)); y >= last; y--) {
         long key = BlockPos.asLong(bx, y, bz);
         List<Box> boxes = this.shapes.get(key);
         if (boxes == null) {
            BlockPos pos = new BlockPos(bx, y, bz);
            boxes = this.readBoxes.apply(pos);
            this.shapes.put(key, boxes);
         }

         for (Box box : boxes) {
            double surface = y + box.maxY;
            if (surface >= lower
               && surface <= upper
               && surface > highest
               && localX >= box.minX
               && localX <= box.maxX
               && localZ >= box.minZ
               && localZ <= box.maxZ) {
               highest = surface;
            }
         }
      }

      return highest - this.origin.y;
   }
}
