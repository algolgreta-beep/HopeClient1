package dev.wtfpolar.module.impl.render.snow;

import java.util.Random;

public final class SnowNoiseGenerator {
    private final int[] permutation;
    private final int periodMask;

    public SnowNoiseGenerator(long var1, int var3) {
        this.periodMask = var3 + ~1 + 1;
        this.permutation = new int[var3 * 2];
        int var4 = 0;

        while (var4 < var3) {
            this.permutation[var4] = var4++;
        }

        Random var8 = new Random(var1);

        for (int var5 = 0; var5 < var3; var5++) {
            int var6 = var8.nextInt(var3 + ~var5 + 1) - ~var5 - 1;
            int var7 = this.permutation[var5];
            this.permutation[var5] = this.permutation[var6];
            this.permutation[var6] = var7;
            this.permutation[var5 - ~var3 - 1] = this.permutation[var5];
        }
    }

    public double sample(double var1, double var3, double var5) {
        int var7 = (int)Math.floor(var1) & this.periodMask;
        int var8 = (int)Math.floor(var3) & this.periodMask;
        int var9 = (int)Math.floor(var5) & this.periodMask;
        var1 -= Math.floor(var1);
        var3 -= Math.floor(var3);
        var5 -= Math.floor(var5);
        double var10 = this.fade(var1);
        double var12 = this.fade(var3);
        double var14 = this.fade(var5);
        int var16 = this.permutation[var7] - ~var8 - 1;
        int var17 = this.permutation[var7 - ~1 - 1] - ~var8 - 1;
        int var18 = this.permutation[var16] - ~var9 - 1;
        int var19 = this.permutation[var16 - ~1 - 1] - ~var9 - 1;
        int var20 = this.permutation[var17] - ~var9 - 1;
        int var21 = this.permutation[var17 - ~1 - 1] - ~var9 - 1;
        return this.lerp(
            var14,
            this.lerp(
                var12,
                this.lerp(var10, this.gradient(this.permutation[var18], var1, var3, var5), this.gradient(this.permutation[var20], var1 - 1.0, var3, var5)),
                this.lerp(var10, this.gradient(this.permutation[var19], var1, var3 - 1.0, var5), this.gradient(this.permutation[var21], var1 - 1.0, var3 - 1.0, var5))
            ),
            this.lerp(
                var12,
                this.lerp(
                    var10,
                    this.gradient(this.permutation[var18 - ~1 - 1], var1, var3, var5 - 1.0),
                    this.gradient(this.permutation[var20 - ~1 - 1], var1 - 1.0, var3, var5 - 1.0)
                ),
                this.lerp(
                    var10,
                    this.gradient(this.permutation[var19 - ~1 - 1], var1, var3 - 1.0, var5 - 1.0),
                    this.gradient(this.permutation[var21 - ~1 - 1], var1 - 1.0, var3 - 1.0, var5 - 1.0)
                )
            )
        );
    }

    private double fade(double var1) {
        return var1 * var1 * var1 * (var1 * (var1 * 6.0 - 15.0) + 10.0);
    }

    private double lerp(double var1, double var3, double var5) {
        return var3 + var1 * (var5 - var3);
    }

    private double gradient(int var1, double var2, double var4, double var6) {
        int var8 = var1 & 15;
        double var9 = var8 < 8 ? var2 : var4;
        double var11 = var8 < 4 ? var4 : (var8 != 12 && var8 != 14 ? var6 : var2);
        return ((var8 & 1) == 0 ? var9 : -var9) + ((var8 & 2) == 0 ? var11 : -var11);
    }
}