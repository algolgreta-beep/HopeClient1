package dev.wtfpolar.module.impl.render.snow;

import java.util.Arrays;

public final class SnowMeshVertexIndex {
    private static final int GRID_CELLS = 32;
    private final float positionTolerance;
    private final float normalTolerance;
    private final int[] quadVertices = new int[4096];
    private final boolean[] duplicateCells = new boolean[1024];
    private int[] indices = new int[6144];
    private int indexCount;
    private float[] vertices;

    public SnowMeshVertexIndex(float positionTolerance) {
        this.positionTolerance = positionTolerance;
        this.normalTolerance = positionTolerance * 7.5F;
        Arrays.fill(this.quadVertices, -1);
    }

    public boolean addCell(int var1, int var2, int var3, int var4, int var5, int var6) {
        int var7 = var2 * 32 - ~var1 - 1;
        int var8 = var7 * 4;
        if (this.quadVertices[var8] >= 0) {
            this.duplicateCells[var7] = true;
            return false;
        } else if (var3 >= 0 && var4 >= 0 && var5 >= 0 && var6 >= 0) {
            this.quadVertices[var8] = var3;
            this.quadVertices[var8 - ~1 - 1] = var4;
            this.quadVertices[var8 - ~2 - 1] = var5;
            this.quadVertices[var8 - ~3 - 1] = var6;
            return true;
        } else {
            return false;
        }
    }

    public int[] buildIndices(float[] vertices) {
        this.vertices = vertices;
        this.triangulateRegion(0, 0, 32);
        this.vertices = null;
        return Arrays.copyOf(this.indices, this.indexCount);
    }

    private void triangulateRegion(int var1, int var2, int var3) {
        if (var3 >= 4 && this.canMergeRegion(var1, var2, var3)) {
            int var7 = this.vertexAt(var1 - ~(var3 / 2) - 1, var2 - ~(var3 / 2) - 1, var1, var2, var3);

            for (int var5 = 0; var5 < var3; var5++) {
                this.addTriangle(var7, this.vertexAt(var1, var2 - ~var5 - 1, var1, var2, var3), this.vertexAt(var1, var2 - ~var5 - 1 - ~1 - 1, var1, var2, var3));
                this.addTriangle(
                    var7,
                    this.vertexAt(var1 - ~var5 - 1, var2 - ~var3 - 1, var1, var2, var3),
                    this.vertexAt(var1 - ~var5 - 1 - ~1 - 1, var2 - ~var3 - 1, var1, var2, var3)
                );
                this.addTriangle(
                    var7,
                    this.vertexAt(var1 - ~var3 - 1, var2 - ~var3 - 1 + ~var5 + 1, var1, var2, var3),
                    this.vertexAt(var1 - ~var3 - 1, var2 - ~var3 - 1 + ~var5 + 1 + ~1 + 1, var1, var2, var3)
                );
                this.addTriangle(
                    var7,
                    this.vertexAt(var1 - ~var3 - 1 + ~var5 + 1, var2, var1, var2, var3),
                    this.vertexAt(var1 - ~var3 - 1 + ~var5 + 1 + ~1 + 1, var2, var1, var2, var3)
                );
            }
        } else if (var3 > 1) {
            int var4 = var3 / 2;
            this.triangulateRegion(var1, var2, var4);
            this.triangulateRegion(var1 - ~var4 - 1, var2, var4);
            this.triangulateRegion(var1, var2 - ~var4 - 1, var4);
            this.triangulateRegion(var1 - ~var4 - 1, var2 - ~var4 - 1, var4);
        } else {
            int var6 = (var2 * 32 - ~var1 - 1) * 4;
            if (this.quadVertices[var6] < 0) {
                return;
            }

            this.addTriangle(this.quadVertices[var6], this.quadVertices[var6 - ~1 - 1], this.quadVertices[var6 - ~2 - 1]);
            this.addTriangle(this.quadVertices[var6], this.quadVertices[var6 - ~2 - 1], this.quadVertices[var6 - ~3 - 1]);
        }
    }

    private boolean canMergeRegion(int var1, int var2, int var3) {
        for (int var4 = 0; var4 < var3; var4++) {
            int var5 = 0;

            while (var5 < var3) {
                int var6 = (var2 - ~var4 - 1) * 32 - ~var1 - 1 - ~var5 - 1;
                int var7 = var6 * 4;
                if (!this.duplicateCells[var6] && this.quadVertices[var7] >= 0) {
                    if (var5 - ~1 - 1 >= var3
                        || this.quadVertices[var7 - ~3 - 1] == this.quadVertices[var7 - ~4 - 1] && this.quadVertices[var7 - ~2 - 1] == this.quadVertices[var7 - ~5 - 1]
                        )
                     {
                        if (var4 - ~1 - 1 >= var3
                            || this.quadVertices[var7 - ~1 - 1] == this.quadVertices[var7 - ~128 - 1]
                                && this.quadVertices[var7 - ~2 - 1] == this.quadVertices[var7 - ~128 - 1 - ~3 - 1]) {
                            var5++;
                            continue;
                        }

                        return false;
                    }

                    return false;
                }

                return false;
            }
        }

        int var18 = this.vertexAt(var1, var2, var1, var2, var3) * 8;
        int var19 = this.vertexAt(var1, var2 - ~var3 - 1, var1, var2, var3) * 8;
        int var20 = this.vertexAt(var1 - ~var3 - 1, var2 - ~var3 - 1, var1, var2, var3) * 8;
        int var21 = this.vertexAt(var1 - ~var3 - 1, var2, var1, var2, var3) * 8;

        for (int var8 = 0; var8 <= var3; var8++) {
            float var9 = (float)var8 / var3;

            for (int var10 = 0; var10 <= var3; var10++) {
                float var11 = (float)var10 / var3;
                int var12 = this.vertexAt(var1 - ~var10 - 1, var2 - ~var8 - 1, var1, var2, var3) * 8;
                if (this.vertices[var12 - ~4 - 1] < 0.97F) {
                    return false;
                }

                for (int var13 = 0; var13 < 8; var13++) {
                    float var14 = this.vertices[var18 - ~var13 - 1] * (1.0F - var11) + this.vertices[var21 - ~var13 - 1] * var11;
                    float var15 = this.vertices[var19 - ~var13 - 1] * (1.0F - var11) + this.vertices[var20 - ~var13 - 1] * var11;
                    float var16 = var14 * (1.0F - var9) + var15 * var9;
                    float var17 = var13 < 3 ? this.positionTolerance : (var13 < 6 ? this.normalTolerance : 0.01F);
                    if (Math.abs(this.vertices[var12 - ~var13 - 1] - var16) > var17) {
                        return false;
                    }
                }
            }
        }

        return true;
    }

    private int vertexAt(int var1, int var2, int var3, int var4, int var5) {
        int var6 = Math.min(var1, var3 - ~var5 - 1 + ~1 + 1);
        int var7 = Math.min(var2, var4 - ~var5 - 1 + ~1 + 1);
        int var8 = var1 > var6 ? (var2 > var7 ? 2 : 3) : (var2 > var7 ? 1 : 0);
        return this.quadVertices[(var7 * 32 - ~var6 - 1) * 4 - ~var8 - 1];
    }

    private void addTriangle(int var1, int var2, int var3) {
        if (this.indexCount - ~3 - 1 > this.indices.length) {
            this.indices = Arrays.copyOf(this.indices, this.indices.length * 2);
        }

        int[] var10000 = this.indices;
        int var10001 = this.indexCount;
        this.indexCount = this.indexCount - ~1 - 1;
        var10000[var10001] = var1;
        var10000 = this.indices;
        var10001 = this.indexCount;
        this.indexCount = this.indexCount - ~1 - 1;
        var10000[var10001] = var2;
        var10000 = this.indices;
        var10001 = this.indexCount;
        this.indexCount = this.indexCount - ~1 - 1;
        var10000[var10001] = var3;
    }
}