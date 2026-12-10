package dev.wtfpolar.module.impl.render.snow;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.CancellationException;

public final class SnowTerrainMesher {
    private static final int[][] CELL_EDGES = new int[][]{{0, 4}, {1, 5}, {2, 6}, {3, 7}, {0, 2}, {1, 3}, {4, 6}, {5, 7}, {0, 1}, {2, 3}, {4, 5}, {6, 7}};
    private static final int CELL_WIDTH = 33;
    private final SnowTerrainHeightTile snowTerrainHeightTile;
    private final SnowDensityField snowDensityField;
    private final int[] cellVertices;
    private final int[] cornerDensities = new int[8];
    private final SnowMeshVertexIndex snowMeshVertexIndex;
    private float[] vertices = new float[8192];
    private int[] indices = new int[8192];
    private int vertexFloatCount;
    private int indexCount;

    public SnowTerrainMesher(SnowTerrainHeightTile var1, float var2, float var3, List<SnowFootprint> var4) {
        this(var1, var2, var3, var4, 0.006F);
    }

    public SnowTerrainMesher(SnowTerrainHeightTile var1, float var2, float var3, List<SnowFootprint> var4, float var5) {
        this(var1, var2, var3, var4, var5, false);
    }

    public SnowTerrainMesher(SnowTerrainHeightTile snowTerrainHeightTile, float var2, float var3, List<SnowFootprint> var4, float var5, boolean var6) {
        this.snowTerrainHeightTile = snowTerrainHeightTile;
        this.snowMeshVertexIndex = new SnowMeshVertexIndex(var5);
        this.snowDensityField = new SnowDensityField(snowTerrainHeightTile, var2, var3, var4, var6);
        this.cellVertices = new int[1089 * (snowTerrainHeightTile.getLayerCount() + ~1 + 1)];
        Arrays.fill(this.cellVertices, -1);
    }

    public SnowTerrainMesh build() {
        for (int var1 = -1; var1 < 32; var1++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException();
            }

            for (int var2 = -1; var2 < 32; var2++) {
                int var3 = Math.max(
                    0,
                    Math.min(
                            Math.min(this.snowDensityField.minLayerAt(var2, var1), this.snowDensityField.minLayerAt(var2 - ~1 - 1, var1)),
                            Math.min(this.snowDensityField.minLayerAt(var2, var1 - ~1 - 1), this.snowDensityField.minLayerAt(var2 - ~1 - 1, var1 - ~1 - 1))
                        )
                        + ~1
                        + 1
                );
                int var4 = Math.min(
                    this.snowTerrainHeightTile.getLayerCount() + ~2 + 1,
                    Math.max(
                        Math.max(this.snowDensityField.maxLayerAt(var2, var1), this.snowDensityField.maxLayerAt(var2 - ~1 - 1, var1)),
                        Math.max(this.snowDensityField.maxLayerAt(var2, var1 - ~1 - 1), this.snowDensityField.maxLayerAt(var2 - ~1 - 1, var1 - ~1 - 1))
                    )
                );

                for (int var5 = this.snowDensityField.nextActiveLayer(var3); var5 <= var4; var5 = this.snowDensityField.nextActiveLayer(var5 - ~1 - 1)) {
                    this.buildCellVertex(var2, var5, var1);
                }
            }
        }

        for (int var11 = 0; var11 < 32; var11++) {
            if (Thread.currentThread().isInterrupted()) {
                throw new CancellationException();
            }

            for (int var13 = 0; var13 < 32; var13++) {
                int var15 = Math.max(
                    1,
                    Math.min(
                            this.snowDensityField.minLayerAt(var13, var11),
                            Math.min(this.snowDensityField.minLayerAt(var13 - ~1 - 1, var11), this.snowDensityField.minLayerAt(var13, var11 - ~1 - 1))
                        )
                        + ~1
                        + 1
                );
                int var16 = Math.min(
                    this.snowTerrainHeightTile.getLayerCount() + ~2 + 1,
                    Math.max(
                        this.snowDensityField.maxLayerAt(var13, var11),
                        Math.max(this.snowDensityField.maxLayerAt(var13 - ~1 - 1, var11), this.snowDensityField.maxLayerAt(var13, var11 - ~1 - 1))
                    )
                );

                for (int var17 = this.snowDensityField.nextActiveLayer(var15); var17 <= var16; var17 = this.snowDensityField.nextActiveLayer(var17 - ~1 - 1)) {
                    int var6 = this.snowDensityField.densityAt(var13, var17, var11);
                    if (var6 < 0 != this.snowDensityField.densityAt(var13 - ~1 - 1, var17, var11) < 0) {
                        this.addQuad(
                            this.vertexAt(var13, var17 + ~1 + 1, var11 + ~1 + 1),
                            this.vertexAt(var13, var17, var11 + ~1 + 1),
                            this.vertexAt(var13, var17, var11),
                            this.vertexAt(var13, var17 + ~1 + 1, var11),
                            var6 >= 0
                        );
                    }

                    if (var6 < 0 != this.snowDensityField.densityAt(var13, var17 - ~1 - 1, var11) < 0) {
                        int var7 = this.vertexAt(var13 + ~1 + 1, var17, var11 + ~1 + 1);
                        int var8 = this.vertexAt(var13 + ~1 + 1, var17, var11);
                        int var9 = this.vertexAt(var13, var17, var11);
                        int var10 = this.vertexAt(var13, var17, var11 + ~1 + 1);
                        if (var6 < 0) {
                            this.addQuad(var7, var8, var9, var10, false);
                        } else if (!this.snowMeshVertexIndex.addCell(var13, var11, var7, var8, var9, var10)) {
                            this.addQuad(var7, var8, var9, var10, true);
                        }
                    }

                    if (var6 < 0 != this.snowDensityField.densityAt(var13, var17, var11 - ~1 - 1) < 0) {
                        this.addQuad(
                            this.vertexAt(var13 + ~1 + 1, var17 + ~1 + 1, var11),
                            this.vertexAt(var13, var17 + ~1 + 1, var11),
                            this.vertexAt(var13, var17, var11),
                            this.vertexAt(var13 + ~1 + 1, var17, var11),
                            var6 >= 0
                        );
                    }
                }
            }
        }

        int[] var12 = this.snowMeshVertexIndex.buildIndices(this.vertices);
        int[] var14 = Arrays.copyOf(this.indices, this.indexCount - ~var12.length - 1);
        System.arraycopy(var12, 0, var14, this.indexCount, var12.length);
        return new SnowTerrainMesh(
                this.snowTerrainHeightTile.getOriginX(), this.snowTerrainHeightTile.getMinY(), this.snowTerrainHeightTile.getOriginZ(), Arrays.copyOf(this.vertices, this.vertexFloatCount), var14
            )
            .compact();
    }

    private void buildCellVertex(int var1, int var2, int var3) {
        int var4 = 0;
        int var5 = 0;
        int var6 = 0;

        for (int var7 = 0; var7 < 8; var7++) {
            int var8 = var1 - ~(var7 >> 2 & 1) - 1;
            int var9 = var3 - ~(var7 & 1) - 1;
            this.cornerDensities[var7] = this.snowDensityField.densityAt(var8, var2 - ~(var7 >> 1 & 1) - 1, var9);
            if (this.cornerDensities[var7] < 0) {
                var4++;
            }

            int var10 = this.snowTerrainHeightTile.surfaceFlagsAt(var8, var9);
            var5 = Math.max(var5, var10 >> 4);
            var6 = Math.max(var6, var10 & 15);
        }

        if (var4 != 0 && var4 != 8) {
            float var18 = 0.0F;
            float var19 = 0.0F;
            float var20 = 0.0F;
            int var21 = 0;

            for (int[] var14 : CELL_EDGES) {
                int var15 = var14[0];
                int var16 = var14[1];
                if (this.cornerDensities[var15] < 0 != this.cornerDensities[var16] < 0) {
                    float var17 = (float)this.cornerDensities[var15] / (this.cornerDensities[var15] + ~this.cornerDensities[var16] + 1);
                    var18 += (var15 >> 2 & 1) + var17 * ((var16 >> 2 & 1) + ~(var15 >> 2 & 1) + 1);
                    var19 += (var15 >> 1 & 1) + var17 * ((var16 >> 1 & 1) + ~(var15 >> 1 & 1) + 1);
                    var20 += (var15 & 1) + var17 * ((var16 & 1) + ~(var15 & 1) + 1);
                    var21++;
                }
            }

            int[] var22 = this.cornerDensities;
            float var23 = var22[0] - ~var22[1] - 1 - ~var22[2] - 1 - ~var22[3] - 1 + ~var22[4] + 1 + ~var22[5] + 1 + ~var22[6] + 1 + ~var22[7] + 1;
            float var25 = var22[0] - ~var22[1] - 1 - ~var22[4] - 1 - ~var22[5] - 1 + ~var22[2] + 1 + ~var22[3] + 1 + ~var22[6] + 1 + ~var22[7] + 1;
            float var27 = var22[0] - ~var22[2] - 1 - ~var22[4] - 1 - ~var22[6] - 1 + ~var22[1] + 1 + ~var22[3] + 1 + ~var22[5] + 1 + ~var22[7] + 1;
            float var29 = (float)Math.sqrt(var23 * var23 + var25 * var25 + var27 * var27);
            if (var29 < 1.0E-4F) {
                var23 = 0.0F;
                var25 = 1.0F;
                var27 = 0.0F;
            } else {
                var23 /= var29;
                var25 /= var29;
                var27 /= var29;
            }

            if (this.vertexFloatCount - ~8 - 1 > this.vertices.length) {
                this.vertices = Arrays.copyOf(this.vertices, this.vertices.length * 2);
            }

            this.cellVertices[this.cellIndex(var1, var2, var3)] = this.vertexFloatCount / 8;
            float[] var10000 = this.vertices;
            int var10001 = this.vertexFloatCount;
            this.vertexFloatCount = this.vertexFloatCount - ~1 - 1;
            var10000[var10001] = (var1 + 0.5F + var18 / var21) * 0.25F;
            var10000 = this.vertices;
            var10001 = this.vertexFloatCount;
            this.vertexFloatCount = this.vertexFloatCount - ~1 - 1;
            var10000[var10001] = (var2 + 0.5F + var19 / var21) * 0.25F;
            var10000 = this.vertices;
            var10001 = this.vertexFloatCount;
            this.vertexFloatCount = this.vertexFloatCount - ~1 - 1;
            var10000[var10001] = (var3 + 0.5F + var20 / var21) * 0.25F;
            var10000 = this.vertices;
            var10001 = this.vertexFloatCount;
            this.vertexFloatCount = this.vertexFloatCount - ~1 - 1;
            var10000[var10001] = var23;
            var10000 = this.vertices;
            var10001 = this.vertexFloatCount;
            this.vertexFloatCount = this.vertexFloatCount - ~1 - 1;
            var10000[var10001] = var25;
            var10000 = this.vertices;
            var10001 = this.vertexFloatCount;
            this.vertexFloatCount = this.vertexFloatCount - ~1 - 1;
            var10000[var10001] = var27;
            var10000 = this.vertices;
            var10001 = this.vertexFloatCount;
            this.vertexFloatCount = this.vertexFloatCount - ~1 - 1;
            var10000[var10001] = var5 / 15.0F;
            var10000 = this.vertices;
            var10001 = this.vertexFloatCount;
            this.vertexFloatCount = this.vertexFloatCount - ~1 - 1;
            var10000[var10001] = var6 / 15.0F;
        }
    }

    private int vertexAt(int var1, int var2, int var3) {
        return this.cellVertices[this.cellIndex(var1, var2, var3)];
    }

    private int cellIndex(int var1, int var2, int var3) {
        return (var2 * 33 - ~var3 - 1 - ~1 - 1) * 33 - ~var1 - 1 - ~1 - 1;
    }

    private void addQuad(int var1, int var2, int var3, int var4, boolean var5) {
        if (var1 >= 0 && var2 >= 0 && var3 >= 0 && var4 >= 0) {
            if (!(
                    this.vertices[var1 * 8 - ~4 - 1]
                            + this.vertices[var2 * 8 - ~4 - 1]
                            + this.vertices[var3 * 8 - ~4 - 1]
                            + this.vertices[var4 * 8 - ~4 - 1]
                        < 0.0F
                )
                || !this.isQuadBuried(var1, var2, var3, var4)) {
                if (this.indexCount - ~6 - 1 > this.indices.length) {
                    this.indices = Arrays.copyOf(this.indices, this.indices.length * 2);
                }

                int[] var10000 = this.indices;
                int var10001 = this.indexCount;
                this.indexCount = this.indexCount - ~1 - 1;
                var10000[var10001] = var1;
                var10000 = this.indices;
                var10001 = this.indexCount;
                this.indexCount = this.indexCount - ~1 - 1;
                var10000[var10001] = var5 ? var2 : var3;
                var10000 = this.indices;
                var10001 = this.indexCount;
                this.indexCount = this.indexCount - ~1 - 1;
                var10000[var10001] = var5 ? var3 : var2;
                var10000 = this.indices;
                var10001 = this.indexCount;
                this.indexCount = this.indexCount - ~1 - 1;
                var10000[var10001] = var1;
                var10000 = this.indices;
                var10001 = this.indexCount;
                this.indexCount = this.indexCount - ~1 - 1;
                var10000[var10001] = var5 ? var3 : var4;
                var10000 = this.indices;
                var10001 = this.indexCount;
                this.indexCount = this.indexCount - ~1 - 1;
                var10000[var10001] = var5 ? var4 : var3;
            }
        }
    }

    private boolean isQuadBuried(int var1, int var2, int var3, int var4) {
        int var5 = var1 * 8;
        int var6 = var2 * 8;
        int var7 = var3 * 8;
        int var8 = var4 * 8;
        int var9 = (int)Math.floor(
            Math.min(Math.min(this.vertices[var5], this.vertices[var6]), Math.min(this.vertices[var7], this.vertices[var8])) / 0.25F
        );
        int var10 = (int)Math.floor(
            Math.max(Math.max(this.vertices[var5], this.vertices[var6]), Math.max(this.vertices[var7], this.vertices[var8])) / 0.25F
        );
        int var11 = (int)Math.floor(
            Math.min(
                    Math.min(this.vertices[var5 - ~2 - 1], this.vertices[var6 - ~2 - 1]),
                    Math.min(this.vertices[var7 - ~2 - 1], this.vertices[var8 - ~2 - 1])
                )
                / 0.25F
        );
        int var12 = (int)Math.floor(
            Math.max(
                    Math.max(this.vertices[var5 - ~2 - 1], this.vertices[var6 - ~2 - 1]),
                    Math.max(this.vertices[var7 - ~2 - 1], this.vertices[var8 - ~2 - 1])
                )
                / 0.25F
        );
        float var13 = this.snowTerrainHeightTile.getMinY()
            + Math.max(
                Math.max(this.vertices[var5 - ~1 - 1], this.vertices[var6 - ~1 - 1]),
                Math.max(this.vertices[var7 - ~1 - 1], this.vertices[var8 - ~1 - 1])
            );

        for (int var14 = var11; var14 <= var12; var14++) {
            for (int var15 = var9; var15 <= var10; var15++) {
                if (!(this.snowTerrainHeightTile.heightAt(var15, var14) > var13)) {
                    return false;
                }
            }
        }

        return true;
    }
}