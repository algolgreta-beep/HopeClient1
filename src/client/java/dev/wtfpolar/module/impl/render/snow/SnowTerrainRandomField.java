package dev.wtfpolar.module.impl.render.snow;

import java.util.ArrayList;

public final class SnowTerrainRandomField {
    private static final int RIDGE_GRID_SPACING = 14;
    private static final double MAX_DRIFT_HEIGHT = 1.15;
    private final double[] driftHeights = new double[1444];

    public SnowTerrainRandomField(SnowTerrainHeightTile var1, boolean var2) {
        if (var2) {
            ArrayList var3 = new ArrayList();
            int var4 = Math.floorDiv(var1.getOriginX(), 14) + ~2 + 1;
            int var5 = Math.floorDiv(var1.getOriginZ(), 14) + ~2 + 1;
            int var6 = Math.floorDiv(var1.getOriginX() - ~8 - 1, 14) - ~2 - 1;
            int var7 = Math.floorDiv(var1.getOriginZ() - ~8 - 1, 14) - ~2 - 1;

            for (int var8 = var5; var8 <= var7; var8++) {
                for (int var9 = var4; var9 <= var6; var9++) {
                    long var10 = this.mixSeed(var9 * 7146057691288625177L ^ var8 * -7046029254386353131L ^ 1511508451L);
                    if (!(this.unitDouble(var10) < 0.12)) {
                        double var12 = (var9 + 0.2 + this.unitDouble(this.mixSeed(var10 - ~1L - 1L)) * 0.6) * 14.0;
                        double var14 = (var8 + 0.2 + this.unitDouble(this.mixSeed(var10 - ~2L - 1L)) * 0.6) * 14.0;
                        double var16 = 0.65 + (this.unitDouble(this.mixSeed(var10 - ~3L - 1L)) - 0.5) * 0.7;
                        var3.add(
                            new SnowDriftRidge(
                                var12,
                                var14,
                                Math.cos(var16),
                                Math.sin(var16),
                                5.5 + this.unitDouble(this.mixSeed(var10 - ~4L - 1L)) * 2.5,
                                1.8 + this.unitDouble(this.mixSeed(var10 - ~5L - 1L)) * 0.9,
                                9.0 + this.unitDouble(this.mixSeed(var10 - ~6L - 1L)) * 4.0,
                                0.8 + this.unitDouble(this.mixSeed(var10 - ~7L - 1L)) * 0.3,
                                (this.unitDouble(this.mixSeed(var10 - ~8L - 1L)) - 0.5) * 4.0,
                                this.unitDouble(this.mixSeed(var10 - ~9L - 1L)) * Math.PI * 2.0
                            )
                        );
                    }
                }
            }

            for (int var18 = -3; var18 <= 34; var18++) {
                for (int var19 = -3; var19 <= 34; var19++) {
                    if (Float.isFinite(var1.heightAt(var19, var18))) {
                        double var20 = 0.0;

                        for (SnowDriftRidge var24 : ((java.lang.Iterable<SnowDriftRidge>)(java.lang.Iterable<?>)(var3))) {
                            double var22 = var24.heightAt(var1.worldX(var19), var1.worldZ(var18));
                            var20 += var22 * (1.0 - var20 / 1.15);
                        }

                        this.driftHeights[this.sampleIndex(var19, var18)] = var20;
                    }
                }
            }
        }
    }

    public double heightAt(int var1, int var2) {
        return this.driftHeights[this.sampleIndex(var1, var2)];
    }

    private int sampleIndex(int var1, int var2) {
        return (var2 + ~-3 + 1) * 38 - ~var1 - 1 + ~-3 + 1;
    }

    private long mixSeed(long var1) {
        var1 = (var1 ^ var1 >>> 30) * -4658895280553007687L;
        var1 = (var1 ^ var1 >>> 27) * -7723592293110705685L;
        return var1 ^ var1 >>> 31;
    }

    private double unitDouble(long var1) {
        return (var1 >>> 11) * 1.110223E-16F;
    }
}