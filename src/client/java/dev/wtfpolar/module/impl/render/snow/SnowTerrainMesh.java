package dev.wtfpolar.module.impl.render.snow;

import java.util.Arrays;

public record SnowTerrainMesh(int originX, int originY, int originZ, float[] vertices, int[] indices) {
    public int vertexCount() {
        return this.vertices.length / 8;
    }

    public boolean isEmpty() {
        return this.indices.length == 0;
    }

    public SnowTerrainMesh compact() {
        int[] var1 = new int[this.vertexCount()];
        Arrays.fill(var1, -1);

        for (int var5 : this.indices) {
            var1[var5] = 0;
        }

        int var6 = 0;

        for (int var7 = 0; var7 < var1.length; var7++) {
            if (var1[var7] == 0) {
                var1[var7] = var6++;
            }
        }

        if (var6 == this.vertexCount()) {
            return this;
        }

        float[] var8 = new float[var6 * 8];

        for (int var9 = 0; var9 < var1.length; var9++) {
            if (var1[var9] >= 0) {
                System.arraycopy(this.vertices, var9 * 8, var8, var1[var9] * 8, 8);
            }
        }

        int[] var10 = new int[this.indices.length];

        for (int var11 = 0; var11 < this.indices.length; var11++) {
            var10[var11] = var1[this.indices[var11]];
        }

        return new SnowTerrainMesh(this.originX, this.originY, this.originZ, var8, var10);
    }
}