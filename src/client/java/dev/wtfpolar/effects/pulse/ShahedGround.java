package dev.wtfpolar.effects.pulse;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.client.util.math.MatrixStack.Entry;

record ShahedGround(List<ShahedGround.Contact> contacts, List<ShahedGround.Cell> cells) {
   static final ShahedGround EMPTY = new ShahedGround(List.of(), List.of());
   private static final double CRACK_RADIUS = 4.2;
   private static final int GRID = 4;

   static ShahedGround capture(ClientWorld level, ShahedSurface surface, double seed) {
      if (surface.block() == null) {
         return EMPTY;
      }

      Vec3d origin = surface.origin();
      BlockPos base = surface.block();
      List<ShahedGround.Contact> contacts = new ArrayList<>();
      List<ShahedGround.Cell> cells = new ArrayList<>();
      int extent = (int)Math.ceil(4.7);
      int groundY = (int)Math.floor(origin.y - 0.01);

      for (int x = base.getX() - extent; x <= base.getX() + extent; x++) {
         for (int z = base.getZ() - extent; z <= base.getZ() + extent; z++) {
            float dx = (float)(x + 0.5 - origin.x);
            float dz = (float)(z + 0.5 - origin.z);
            float distance = (float)Math.sqrt(dx * dx + dz * dz);
            int stage = Math.round(9.5F - 2.3F * distance + (cellNoise(x, z, 2) - 0.5F) * 3.0F);
            double crackLimit = 4.2 + (cellNoise(x, z, 1) - 0.5F) * 1.2F;
            if (!(distance > Math.max(4.2, crackLimit)) && level.isPosLoaded(x, z)) {
               for (int y = groundY + 1; y >= groundY - 2; y--) {
                  if (y >= level.getBottomY() && y <= level.getTopYInclusive()) {
                     BlockPos pos = new BlockPos(x, y, z);
                     BlockState state = level.getBlockState(pos);
                     if (!state.getFluidState().isEmpty()) {
                        break;
                     }

                     List<Box> shape = state.getCollisionShape(level, pos).getBoundingBoxes();
                     if (!shape.isEmpty()) {
                        if (state.getRenderType() == BlockRenderType.MODEL) {
                           double top = shape.stream().mapToDouble(box -> box.maxY).max().orElse(0.0);
                           if (stage >= 0 && distance <= crackLimit) {
                              contacts.add(new ShahedGround.Contact(pos, state, Math.min(stage, 9), distance, pos.getY() + top));
                           }

                           if (distance <= 4.2) {
                              addCells(cells, origin, pos, shape, seed);
                           }
                        }
                        break;
                     }
                  }
               }
            }
         }
      }

      contacts.sort(Comparator.comparingDouble(ShahedGround.Contact::distance));
      return new ShahedGround(List.copyOf(contacts), List.copyOf(cells));
   }

   static float cellNoise(int x, int z, int salt) {
      long hash = x * 73856093L ^ z * 19349663L ^ salt * 83492791L;
      hash ^= hash >>> 13;
      hash *= 1540483477L;
      hash ^= hash >>> 15;
      return (float)(hash & 65535L) / 65535.0F;
   }

   private static void addCells(List<ShahedGround.Cell> out, Vec3d origin, BlockPos block, List<Box> shape, double seed) {
      double x = block.getX() - origin.x;
      double y = block.getY() - origin.y;
      double z = block.getZ() - origin.z;

      for (int u = 0; u < 4; u++) {
         for (int v = 0; v < 4; v++) {
            double x0 = u / 4.0;
            double x1 = (u + 1) / 4.0;
            double z0 = v / 4.0;
            double z1 = (v + 1) / 4.0;
            double px = (x0 + x1) * 0.5;
            double pz = (z0 + z1) * 0.5;
            Box top = null;

            for (Box box : shape) {
               if (px >= box.minX
                  && px < box.maxX
                  && pz >= box.minZ
                  && pz < box.maxZ
                  && (top == null || box.maxY > top.maxY)) {
                  top = box;
               }
            }

            if (top != null) {
               double height = y + top.maxY + 0.012;
               double ax = x + Math.max(x0, top.minX);
               double bx = x + Math.min(x1, top.maxX);
               double az = z + Math.max(z0, top.minZ);
               double bz = z + Math.min(z1, top.maxZ);
               out.add(
                  new ShahedGround.Cell(point(ax, height, az, seed), point(ax, height, bz, seed), point(bx, height, bz, seed), point(bx, height, az, seed))
               );
            }
         }
      }
   }

   private static ShahedGroundPaint point(double x, double y, double z, double seed) {
      return ShahedGroundPaint.sample(new Vec3d(x, y, z), ShahedVisual.LIGHT, seed);
   }

   static void render(List<ShahedGround.Cell> cells, Entry pose, VertexConsumer vertices, double tau, double ambient) {
      if (!cells.isEmpty()) {
         ShahedGroundPaint.Frame frame = new ShahedGroundPaint.Frame(tau);

         for (ShahedGround.Cell cell : cells) {
            ShahedVisual.vertex(pose, vertices, cell.a.position(), cell.a.color(frame, ambient));
            ShahedVisual.vertex(pose, vertices, cell.b.position(), cell.b.color(frame, ambient));
            ShahedVisual.vertex(pose, vertices, cell.c.position(), cell.c.color(frame, ambient));
            ShahedVisual.vertex(pose, vertices, cell.d.position(), cell.d.color(frame, ambient));
         }
      }
   }

   record Cell(ShahedGroundPaint a, ShahedGroundPaint b, ShahedGroundPaint c, ShahedGroundPaint d) {
   }

   record Contact(BlockPos block, BlockState state, int stage, double distance, double top) {
   }
}
