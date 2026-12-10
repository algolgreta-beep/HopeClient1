package dev.wtfpolar.module.impl.render.snow;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;

public record SnowTerrainGpuTile(int x, int y, int z, float height, int count, GpuBuffer buffer, GpuBuffer indices, VertexFormat.IndexType indexType, long appearedAt)
    implements AutoCloseable {

    @Override
    public void close() {
        this.buffer.close();
        this.indices.close();
    }
}