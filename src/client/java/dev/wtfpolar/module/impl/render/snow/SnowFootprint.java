package dev.wtfpolar.module.impl.render.snow;

public final class SnowFootprint {
    private final double x;
    private final double y;
    private final double z;
    private final double cosine;
    private final double sine;
    private final double mirrorSign;
    private final long createdAtTick;

    public SnowFootprint(double var1, double var3, double var5, double var7, long var9) {
        this(var1, var3, var5, var7, false, var9);
    }

    public SnowFootprint(double var1, double var3, double var5, double var7, boolean var9, long createdAtTick) {
        this.x = var1;
        this.y = var3;
        this.z = var5;
        this.cosine = Math.cos(var7);
        this.sine = Math.sin(var7);
        this.mirrorSign = var9 ? -1.0 : 1.0;
        this.createdAtTick = createdAtTick;
    }

    public double getX() {
        return this.x;
    }

    public double getY() {
        return this.y;
    }

    public double getZ() {
        return this.z;
    }

    public long getCreatedAtTick() {
        return this.createdAtTick;
    }

    public double signedDistance(double var1, double var3, double var5) {
        double var7 = var1 - this.x;
        double var9 = var5 - this.z;
        double var11 = (var7 * this.cosine + var9 * this.sine) * this.mirrorSign;
        double var13 = -var7 * this.sine + var9 * this.cosine;
        double var15 = this.ellipseDistance(var11 - 0.025, var13 - 0.105, 0.19, 0.26);
        double var17 = this.ellipseDistance(var11 + 0.015, var13 + 0.205, 0.14, 0.14);
        double var19 = this.ellipseDistance(var11 - 0.02, var13 + 0.045, 0.11, 0.21);
        double var21 = Math.min(var15, Math.min(var17, var19));
        double var23 = Math.abs(var3 - this.y - 0.46) - 0.36;
        double var25 = Math.hypot(Math.max(var21, 0.0), Math.max(var23, 0.0));
        return var25 + Math.min(Math.max(var21, var23), 0.0) - 0.035;
    }

    private double ellipseDistance(double var1, double var3, double var5, double var7) {
        return (Math.hypot(var1 / var5, var3 / var7) - 1.0) * Math.min(var5, var7);
    }

    public boolean affectsColumn(double var1, double var3) {
        return Math.abs(var1 - this.x) <= 0.65 && Math.abs(var3 - this.z) <= 0.65;
    }

    public boolean intersectsTile(int var1, int var2, int var3) {
        return this.x >= var1 + ~1 + 1
            && this.x <= var1 - ~var3 - 1 - ~1 - 1
            && this.z >= var2 + ~1 + 1
            && this.z <= var2 - ~var3 - 1 - ~1 - 1;
    }
}