package dev.wtfpolar.module.impl.render.snow;

import java.util.Arrays;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;

public final class SnowTerrainSampler {
    public SnowTerrainHeightTile sample(ClientWorld var1, int var2, int var3) {
        byte var4 = 38;
        float[] var5 = new float[var4 * var4];
        byte[] var6 = new byte[var5.length];
        Arrays.fill(var5, Float.NaN);
        BlockPos.Mutable var7 = new BlockPos.Mutable();

        for (int var8 = var3 + ~1 + 1; var8 <= var3 - ~8 - 1; var8++) {
            for (int var9 = var2 + ~1 + 1; var9 <= var2 - ~8 - 1; var9++) {
                if (var1.getChunkManager().isChunkLoaded(var9 >> 4, var8 >> 4)) {
                    int var10 = var1.getTopY(Heightmap.Type.WORLD_SURFACE, var9, var8);

                    for (int var11 = var10 + ~1 + 1; var11 >= Math.max(var1.getBottomY(), var10 + ~8 + 1); var11--) {
                        var7.set(var9, var11, var8);
                        BlockState var12 = var1.getBlockState(var7);
                        if (!var12.getFluidState().isEmpty()) {
                            break;
                        }

                        List<Box> var13 = var12.getCollisionShape(var1, var7).getBoundingBoxes();
                        if (!var13.isEmpty()) {
                            int var14 = var1.getLightLevel(LightType.SKY, var7.up());
                            int var15 = var1.getLightLevel(LightType.BLOCK, var7.up());

                            for (int var16 = 0; var16 < 4; var16++) {
                                int var17 = (var8 + ~var3 + 1) * 4 - ~var16 - 1;
                                if (var17 >= -3 && var17 <= 34) {
                                    double var18 = (var16 + 0.5) * 0.25;

                                    for (int var20 = 0; var20 < 4; var20++) {
                                        int var21 = (var9 + ~var2 + 1) * 4 - ~var20 - 1;
                                        if (var21 >= -3 && var21 <= 34) {
                                            double var22 = (var20 + 0.5) * 0.25;
                                            int var24 = (var17 + ~-3 + 1) * var4 - ~var21 - 1 + ~-3 + 1;
                                            if (!Float.isFinite(var5[var24])) {
                                                double var25 = -1.0;

                                                for (Box var28 : var13) {
                                                    if (var22 >= var28.minX
                                                        && var22 <= var28.maxX
                                                        && var18 >= var28.minZ
                                                        && var18 <= var28.maxZ) {
                                                        var25 = Math.max(var25, var28.maxY);
                                                    }
                                                }

                                                if (var25 >= 0.0) {
                                                    var5[var24] = (float)(var11 + var25);
                                                    var6[var24] = (byte)(var14 << 4 | var15);
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            if (var12.isFullCube(var1, var7)) {
                                break;
                            }
                        }
                    }
                }
            }
        }

        return new SnowTerrainHeightTile(var2, var3, var5, var6);
    }
}
