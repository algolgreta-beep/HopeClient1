package dev.wtfpolar.module.impl.render.snow;

public record SnowTrackPoint(double x, double y, double z) {

    public double distanceSquared(SnowTrackPoint var1) {
        double var2 = this.x - var1.x;
        double var4 = this.y - var1.y;
        double var6 = this.z - var1.z;
        return var2 * var2 + var4 * var4 + var6 * var6;
    }
}