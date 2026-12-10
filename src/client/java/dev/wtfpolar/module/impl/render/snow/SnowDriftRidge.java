package dev.wtfpolar.module.impl.render.snow;

public record SnowDriftRidge(double x, double z, double cosine, double sine, double windward, double leeward, double length, double peak, double bend, double phase) {
    public double heightAt(double var1, double var3) {
        double var5 = var1 - this.x;
        double var7 = var3 - this.z;
        double var9 = (var5 * this.cosine + var7 * this.sine) / this.length;
        if (Math.abs(var9) >= 1.0) {
            return 0.0;
        }

        double var11 = this.bend * (var9 * var9 - 0.25) + Math.sin(var9 * 3.2 + this.phase) * 0.8;
        double var13 = -var5 * this.sine + var7 * this.cosine - var11;
        double var15 = var13 < 0.0 ? this.windward : this.leeward;
        var15 *= 0.9 + Math.cos(var9 * 2.0 + this.phase) * 0.1;
        double var17 = Math.abs(var13) / var15;
        if (var17 >= 1.0) {
            return 0.0;
        }

        double var19 = Math.max(0.0, (Math.abs(var9) - 0.12) / 0.88);
        double var21 = 0.91 + Math.cos(var9 * 2.4 + this.phase) * 0.09;
        return this.peak * var21 * (1.0 - this.fade(var17)) * (1.0 - this.fade(var19));
    }

    private double fade(double var1) {
        return var1 * var1 * var1 * (var1 * (var1 * 6.0 - 15.0) + 10.0);
    }
}