package dev.wtfpolar.module.impl.render.snow;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;

public final class SnowDensityField {
    private static final int GRID_WIDTH = 34;
    private static final double SURFACE_PADDING = 0.125;
    private static final SnowNoiseGenerator COARSE_NOISE = new SnowNoiseGenerator(0L, 4);
    private static final SnowNoiseGenerator DETAIL_NOISE = new SnowNoiseGenerator(1L, 32);
    private final SnowTerrainHeightTile snowTerrainHeightTile;
    private final short[] densitySamples;
    private final int[] minLayerByColumn = new int[1156];
    private final int[] maxLayerByColumn = new int[1156];
    private final int[] nextActiveLayer;

    public SnowDensityField(SnowTerrainHeightTile snowTerrainHeightTile, float var2, float var3, List<SnowFootprint> var4, boolean var5) {
        this.snowTerrainHeightTile = snowTerrainHeightTile;
        SnowTerrainRandomField var6 = new SnowTerrainRandomField(snowTerrainHeightTile, var5);
        double var7 = var5 ? 0.002 : 0.018;
        int var9 = var5 ? 32767 : 127;
        this.densitySamples = new short[1156 * snowTerrainHeightTile.getLayerCount()];
        Arrays.fill(this.densitySamples, (short)(-var9));
        boolean[] var10 = new boolean[snowTerrainHeightTile.getLayerCount()];
        double var11 = var2 + var3 * 0.16 + 0.5;

        for (int var13 = -3; var13 <= 34; var13++) {
            for (int var14 = -3; var14 <= 34; var14++) {
                float var15 = snowTerrainHeightTile.heightAt(var14, var13);
                if (Float.isFinite(var15)) {
                    int var16 = this.heightToLayer(var15 - 0.125 - var11);
                    int var17 = Math.min(var10.length + ~1 + 1, this.heightToLayer(var15 + var6.heightAt(var14, var13) + var11));
                    Arrays.fill(var10, var16, var17 - ~1 - 1, true);
                }
            }
        }

        this.nextActiveLayer = new int[snowTerrainHeightTile.getLayerCount() - ~1 - 1];
        int var37 = snowTerrainHeightTile.getLayerCount();
        this.nextActiveLayer[snowTerrainHeightTile.getLayerCount()] = var37;

        for (int var38 = snowTerrainHeightTile.getLayerCount() + ~1 + 1; var38 >= 0; var38--) {
            if (var10[var38] || var38 - ~1 - 1 < var10.length && var10[var38 - ~1 - 1]) {
                var37 = var38;
            }

            this.nextActiveLayer[var38] = var37;
        }

        SnowDriftScratch var39 = new SnowDriftScratch();
        SnowFootprint[] var40 = new SnowFootprint[var4.size()];

        for (int var41 = -1; var41 <= 32; var41++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException();
            }

            double var42 = snowTerrainHeightTile.worldZ(var41);

            for (int var19 = -1; var19 <= 32; var19++) {
                double var20 = snowTerrainHeightTile.worldX(var19);
                var39.prepareColumn(snowTerrainHeightTile, var6, var19, var41);
                double var22 = var6.heightAt(var19, var41);
                int var24 = this.columnIndex(var19, var41);
                int var25 = var24 * snowTerrainHeightTile.getLayerCount();
                this.minLayerByColumn[var24] = this.heightToLayer(var39.minGroundHeight - 0.125 - var11);
                this.maxLayerByColumn[var24] = Math.min(snowTerrainHeightTile.getLayerCount() + ~1 + 1, this.heightToLayer(var39.maxSnowHeight + var11));
                int var26 = 0;

                for (SnowFootprint var28 : var4) {
                    if (var28.affectsColumn(var20, var42)) {
                        var40[var26++] = var28;
                    }
                }

                for (int var43 = this.nextActiveLayer(this.minLayerByColumn[var24]); var43 <= this.maxLayerByColumn[var24]; var43 = this.nextActiveLayer(var43 - ~1 - 1)) {
                    double var44 = snowTerrainHeightTile.worldY(var43);
                    double var30 = var39.signedDistance(var44) + var2;
                    if (Math.abs(var30) < 0.5) {
                        double var32 = COARSE_NOISE.sample(var20 / 4.0, var44 / 4.0, var42 / 4.0) * 0.5 + 0.5;
                        double var34 = DETAIL_NOISE.sample(var20 * 2.0, var44 * 2.0, var42 * 2.0);
                        var30 += (var32 * 0.09 + var34 * var7) * var3;

                        for (int var36 = 0; var36 < var26; var36++) {
                            var30 = Math.min(var30, var40[var36].signedDistance(var20, var44 - var22, var42));
                        }
                    }

                    this.densitySamples[var25 - ~var43 - 1] = (short)Math.max(-var9, Math.min(var9, Math.round(var30 * 508.0)));
                }
            }
        }
    }

    public int densityAt(int var1, int var2, int var3) {
        return this.densitySamples[this.columnIndex(var1, var3) * this.snowTerrainHeightTile.getLayerCount() - ~var2 - 1];
    }

    public int minLayerAt(int var1, int var2) {
        return this.minLayerByColumn[this.columnIndex(var1, var2)];
    }

    public int maxLayerAt(int var1, int var2) {
        return this.maxLayerByColumn[this.columnIndex(var1, var2)];
    }

    public int nextActiveLayer(int var1) {
        return this.nextActiveLayer[Math.min(var1, this.snowTerrainHeightTile.getLayerCount())];
    }

    private int columnIndex(int var1, int var2) {
        return (var2 - ~1 - 1) * 34 - ~var1 - 1 - ~1 - 1;
    }

    private int heightToLayer(double var1) {
        if (!Double.isFinite(var1)) {
            return var1 > 0.0 ? this.snowTerrainHeightTile.getLayerCount() : 0;
        } else {
            return Math.max(0, Math.min(this.snowTerrainHeightTile.getLayerCount(), (int)Math.floor((var1 - this.snowTerrainHeightTile.getMinY()) / 0.25 - 0.5) - ~1 - 1));
        }
    }
}