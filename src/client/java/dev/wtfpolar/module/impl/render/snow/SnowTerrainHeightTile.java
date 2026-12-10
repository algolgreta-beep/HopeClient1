package dev.wtfpolar.module.impl.render.snow;

import java.util.Arrays;

public final class SnowTerrainHeightTile {
    public static final int TILE_SIZE = 8;
    public static final int RESOLUTION = 4;
    public static final float STEP = 0.25F;
    public static final int CELLS = 32;
    public static final int MIN_SAMPLE = -3;
    public static final int MAX_SAMPLE = 34;
    public static final int WIDTH = 38;
    private final int originX;
    private final int originZ;
    private final int minY;
    private final int layerCount;
    private final float[] heights;
    private final byte[] surfaceFlags;
    private final int contentHash;

    public SnowTerrainHeightTile(int originX, int originZ, float[] var3, byte[] var4) {
        if (var3.length == 1444 && var4.length == var3.length) {
            this.originX = originX;
            this.originZ = originZ;
            this.heights = (float[])var3.clone();
            this.surfaceFlags = (byte[])var4.clone();
            float var5 = Float.POSITIVE_INFINITY;
            float var6 = Float.NEGATIVE_INFINITY;

            for (float var10 : var3) {
                if (Float.isFinite(var10)) {
                    var5 = Math.min(var5, var10);
                    var6 = Math.max(var6, var10);
                }
            }

            this.minY = Float.isFinite(var5) ? (int)Math.floor(var5) + ~2 + 1 : 0;
            this.layerCount = Float.isFinite(var6) ? ((int)Math.ceil(var6) - ~2 - 1 + ~this.minY + 1) * 4 - ~1 - 1 : 2;
            this.contentHash = 31 * Arrays.hashCode(var3) - ~Arrays.hashCode(var4) - 1;
        } else {
            throw new IllegalArgumentException();
        }
    }

    public int getOriginX() {
        return this.originX;
    }

    public int getOriginZ() {
        return this.originZ;
    }

    public int getMinY() {
        return this.minY;
    }

    public int getLayerCount() {
        return this.layerCount;
    }

    public int getContentHash() {
        return this.contentHash;
    }

    public float heightAt(int var1, int var2) {
        return this.heights[(var2 + ~-3 + 1) * 38 - ~var1 - 1 + ~-3 + 1];
    }

    public int surfaceFlagsAt(int var1, int var2) {
        return this.surfaceFlags[(var2 + ~-3 + 1) * 38 - ~var1 - 1 + ~-3 + 1] & 0xFF;
    }

    public double worldX(int var1) {
        return this.originX + (var1 + 0.5) * 0.25;
    }

    public double worldY(int var1) {
        return this.minY + (var1 + 0.5) * 0.25;
    }

    public double worldZ(int var1) {
        return this.originZ + (var1 + 0.5) * 0.25;
    }
}