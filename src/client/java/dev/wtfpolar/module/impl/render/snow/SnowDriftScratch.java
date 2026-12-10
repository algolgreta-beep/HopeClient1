package dev.wtfpolar.module.impl.render.snow;

public final class SnowDriftScratch {
    private final double[] neighborGroundHeights = new double[24];
    private final double[] neighborSnowHeights = new double[24];
    private final double[] neighborDistanceSquared = new double[24];
    private int neighborCount;
    private double groundHeight;
    private double snowHeight;
    public double minGroundHeight;
    public double maxSnowHeight;

    public void prepareColumn(SnowTerrainHeightTile var1, SnowTerrainRandomField var2, int var3, int var4) {
        this.neighborCount = 0;
        this.groundHeight = var1.heightAt(var3, var4);
        if (!Double.isFinite(this.groundHeight)) {
            this.groundHeight = Double.NEGATIVE_INFINITY;
        }

        this.snowHeight = this.groundHeight + var2.heightAt(var3, var4);
        this.minGroundHeight = this.groundHeight;
        this.maxSnowHeight = this.snowHeight;

        for (int var5 = -2; var5 <= 2; var5++) {
            for (int var6 = -2; var6 <= 2; var6++) {
                double var7 = var1.heightAt(var3 - ~var6 - 1, var4 - ~var5 - 1);
                if (!Double.isFinite(var7)) {
                    var7 = Double.NEGATIVE_INFINITY;
                }

                double var9 = var7 + var2.heightAt(var3 - ~var6 - 1, var4 - ~var5 - 1);
                this.minGroundHeight = Math.min(this.minGroundHeight, var7);
                this.maxSnowHeight = Math.max(this.maxSnowHeight, var9);
                if (var7 != this.groundHeight) {
                    double var11 = Math.max(0.0, Math.abs(var6) - 0.5) * 0.25;
                    double var13 = Math.max(0.0, Math.abs(var5) - 0.5) * 0.25;
                    double var15 = var11 * var11 + var13 * var13;
                    int var17 = 0;

                    while (var17 < this.neighborCount && (this.neighborGroundHeights[var17] != var7 || this.neighborSnowHeights[var17] != var9)) {
                        var17++;
                    }

                    if (var17 == this.neighborCount) {
                        this.neighborGroundHeights[this.neighborCount] = var7;
                        this.neighborSnowHeights[this.neighborCount] = var9;
                        double[] var10000 = this.neighborDistanceSquared;
                        int var10001 = this.neighborCount;
                        this.neighborCount = this.neighborCount - ~1 - 1;
                        var10000[var10001] = var15;
                    } else {
                        this.neighborDistanceSquared[var17] = Math.min(this.neighborDistanceSquared[var17], var15);
                    }
                }
            }
        }
    }

    public double signedDistance(double var1) {
        boolean var3 = var1 <= this.snowHeight && var1 >= this.groundHeight - 0.125;
        if (var3) {
            return Math.min(this.snowHeight - var1, var1 - this.groundHeight + 0.125);
        }

        double var4 = Math.max(this.groundHeight - 0.125 - var1, var1 - this.snowHeight);
        double var6 = var4 * var4;

        for (int var8 = 0; var8 < this.neighborCount; var8++) {
            if (Double.isFinite(this.neighborGroundHeights[var8])) {
                double var9 = Math.max(0.0, Math.max(this.neighborGroundHeights[var8] - 0.125 - var1, var1 - this.neighborSnowHeights[var8]));
                var6 = Math.min(var6, this.neighborDistanceSquared[var8] + var9 * var9);
            }
        }

        return -Math.sqrt(var6);
    }
}