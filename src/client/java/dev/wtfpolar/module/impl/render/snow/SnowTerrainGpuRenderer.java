package dev.wtfpolar.module.impl.render.snow;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.UniformType;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.LongSupplier;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.Vec3d;
import org.joml.FrustumIntersection;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

public final class SnowTerrainGpuRenderer implements AutoCloseable {
    private static final int UNIFORM_BYTES = 144;
    private static final int UNIFORM_STRIDE = 256;
    private static final long APPEAR_DURATION_NANOS = 550000000L;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(
        RenderPipeline.builder()
            .withLocation(Identifier.of("appleclient", "pipeline/snow_terrain"))
            .withVertexShader(Identifier.of("appleclient", "core/snow_terrain"))
            .withFragmentShader(Identifier.of("appleclient", "core/snow_terrain"))
            .withVertexFormat(VertexFormats.POSITION_COLOR_NORMAL, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("SnowTerrain", UniformType.UNIFORM_BUFFER)
            .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
            .withDepthWrite(true)
            .withCull(false)
            .build()
    );
    private final Map<Long, SnowTerrainGpuTile> snowTerrainGpuTilesByLongKey = new HashMap<>();
    private final LongSupplier longSupplier;
    private final ArrayList<SnowTerrainGpuTile> snowTerrainGpuTiles = new ArrayList<>();
    private GpuBuffer uniformBuffer;
    private ByteBuffer uniformStaging;
    private int uniformCapacity;

    public SnowTerrainGpuRenderer() {
        this(System::nanoTime);
    }

    SnowTerrainGpuRenderer(LongSupplier longSupplier) {
        this.longSupplier = longSupplier;
    }

    public void upload(long var1, SnowTerrainMesh var3) {
        SnowTerrainGpuTile var4 = this.snowTerrainGpuTilesByLongKey.get(var1);
        long var5 = var4 == null ? this.longSupplier.getAsLong() : var4.appearedAt();
        if (var3.isEmpty()) {
            this.remove(var1);
        } else {
            VertexFormat.IndexType var7 = var3.vertexCount() <= 65536 ? VertexFormat.IndexType.SHORT : VertexFormat.IndexType.INT;
            ByteBuffer var8 = MemoryUtil.memAlloc(var3.vertexCount() * VertexFormats.POSITION_COLOR_NORMAL.getVertexSize());
            ByteBuffer var9 = null;
            GpuBuffer var10 = null;
            GpuBuffer var11 = null;

            try {
                float[] var12 = var3.vertices();

                for (int var13 = 0; var13 < var12.length; var13 += 8) {
                    var8.putFloat(var12[var13]).putFloat(var12[var13 - ~1 - 1]).putFloat(var12[var13 - ~2 - 1]);
                    var8.put((byte)(var12[var13 + 6] * 255.0F)).put((byte)(var12[var13 + 7] * 255.0F)).put((byte)0).put((byte)-1);
                    var8.put((byte)Math.round(var12[var13 + 3] * 127.0F))
                        .put((byte)Math.round(var12[var13 + 4] * 127.0F))
                        .put((byte)Math.round(var12[var13 + 5] * 127.0F)).put((byte)0);
                }

                var8.flip();
                int indexSize = var7 == VertexFormat.IndexType.SHORT ? 2 : 4;
                var9 = MemoryUtil.memAlloc(var3.indices().length * indexSize);

                for (int var16 : var3.indices()) {
                    if (var7 == VertexFormat.IndexType.SHORT) {
                        var9.putShort((short)var16);
                    } else {
                        var9.putInt(var16);
                    }
                }

                var9.flip();
                var10 = RenderSystem.getDevice().createBuffer(() -> "appleclient:snow_terrain_tile", 32, var8);
                var11 = RenderSystem.getDevice().createBuffer(() -> "appleclient:snow_terrain_indices", 64, var9);
                float var21 = 0.0F;

                for (int var22 = 1; var22 < var3.vertices().length; var22 += 8) {
                    var21 = Math.max(var21, var3.vertices()[var22]);
                }

                this.snowTerrainGpuTilesByLongKey.put(var1, new SnowTerrainGpuTile(var3.originX(), var3.originY(), var3.originZ(), var21, var3.indices().length, var10, var11, var7, var5));
                var10 = null;
                var11 = null;
                if (var4 != null) {
                    var4.close();
                }
            } finally {
                if (var10 != null) {
                    var10.close();
                }

                if (var11 != null) {
                    var11.close();
                }

                if (var9 != null) {
                    MemoryUtil.memFree(var9);
                }

                MemoryUtil.memFree(var8);
            }
        }
    }

    public void remove(long var1) {
        SnowTerrainGpuTile var3 = this.snowTerrainGpuTilesByLongKey.remove(var1);
        if (var3 != null) {
            var3.close();
        }
    }

    public void draw(
        net.minecraft.client.gl.Framebuffer var1, Matrix4f var2, Matrix4f var3, Vec3d var4, int var5, float var6, float var7, float var8, float var9, float var10, float var11
    ) {
        if (!this.snowTerrainGpuTilesByLongKey.isEmpty() && var1.getColorAttachment() != null && var1.getDepthAttachment() != null) {
            Matrix4f var12 = new Matrix4f(var2).mul(var3);
            FrustumIntersection var13 = new FrustumIntersection(var12);
            this.snowTerrainGpuTiles.clear();
            long var14 = this.longSupplier.getAsLong();

            for (SnowTerrainGpuTile var17 : this.snowTerrainGpuTilesByLongKey.values()) {
                float var18 = (float)(var17.x() - var4.x);
                float var19 = (float)(var17.y() - var4.y);
                float var20 = (float)(var17.z() - var4.z);
                float var21 = Math.max(0.0F, Math.abs(var18 + 4.0F) - 5.0F);
                float var22 = Math.max(0.0F, Math.abs(var20 + 4.0F) - 5.0F);
                if (!(var21 * var21 + var22 * var22 >= var11 * var11)
                    && var13.testAab(var18 - 1.0F, var19 - 1.0F, var20 - 1.0F, var18 + 9.0F, var19 + var17.height() + 1.0F, var20 + 9.0F)) {
                    this.snowTerrainGpuTiles.add(var17);
                }
            }

            if (!this.snowTerrainGpuTiles.isEmpty()) {
                this.ensureUniformCapacity(this.snowTerrainGpuTiles.size());

                for (int var25 = 0; var25 < this.snowTerrainGpuTiles.size(); var25++) {
                    SnowTerrainGpuTile var27 = this.snowTerrainGpuTiles.get(var25);
                    int var29 = var25 * 256;
                    var12.get(var29, this.uniformStaging);
                    this.uniformStaging.position(var29 - ~64 - 1);
                    this.writeVec4((float)(var27.x() - var4.x), (float)(var27.y() - var4.y), (float)(var27.z() - var4.z), 0.0F);
                    this.writeVec4((var5 >> 16 & 0xFF) / 255.0F, (var5 >> 8 & 0xFF) / 255.0F, (var5 & 0xFF) / 255.0F, 1.0F);
                    this.writeVec4(var8, var9, var10, 0.0F);
                    float var31 = Math.clamp((float)(var14 + ~var27.appearedAt() + 1L) / 5.5E8F, 0.0F, 1.0F);
                    this.writeVec4(var11, var6, var7, var31 * var31 * (3.0F - 2.0F * var31));
                    this.writeVec4(Math.floorMod(var27.x(), 4096), Math.floorMod(var27.y(), 4096), Math.floorMod(var27.z(), 4096), 0.0F);
                }

                this.uniformStaging.position(0).limit((this.snowTerrainGpuTiles.size() + ~1 + 1) * 256 - ~144 - 1);
                CommandEncoder var26 = RenderSystem.getDevice().createCommandEncoder();
                var26.writeToBuffer(this.uniformBuffer.slice(0L, this.uniformStaging.remaining()), this.uniformStaging);

                try (RenderPass var28 = var26.createRenderPass(
                        () -> "appleclient:snow_terrain", var1.getColorAttachmentView(), OptionalInt.empty(), var1.getDepthAttachmentView(), OptionalDouble.empty()
                    )) {
                    var28.setPipeline(PIPELINE);

                    for (int var30 = 0; var30 < this.snowTerrainGpuTiles.size(); var30++) {
                        SnowTerrainGpuTile var32 = this.snowTerrainGpuTiles.get(var30);
                        var28.setVertexBuffer(0, var32.buffer());
                        var28.setIndexBuffer(var32.indices(), var32.indexType());
                        var28.setUniform("SnowTerrain", this.uniformBuffer.slice(var30 * 256L, 144L));
                        var28.drawIndexed(0, 0, var32.count(), 1);
                    }
                }

                this.uniformStaging.clear();
            }
        }
    }

    private void ensureUniformCapacity(int var1) {
        if (this.uniformCapacity < var1) {
            if (this.uniformBuffer != null) {
                this.uniformBuffer.close();
            }

            if (this.uniformStaging != null) {
                MemoryUtil.memFree(this.uniformStaging);
            }

            this.uniformCapacity = Math.max(32, Integer.highestOneBit(var1 + ~1 + 1) << 1);
            this.uniformStaging = MemoryUtil.memCalloc(this.uniformCapacity * 256);
            this.uniformBuffer = RenderSystem.getDevice().createBuffer(() -> "appleclient:snow_terrain_uniforms", 136, this.uniformCapacity * 256);
        }
    }

    private void writeVec4(float var1, float var2, float var3, float var4) {
        this.uniformStaging.putFloat(var1).putFloat(var2).putFloat(var3).putFloat(var4);
    }

    long geometryBytes() {
        long var1 = 0L;

        for (SnowTerrainGpuTile var4 : this.snowTerrainGpuTilesByLongKey.values()) {
            var1 = var1 - ~(var4.buffer().size() - ~var4.indices().size() - 1L) - 1L;
        }

        return var1;
    }

    @Override
    public void close() {
        for (SnowTerrainGpuTile var2 : this.snowTerrainGpuTilesByLongKey.values()) {
            var2.close();
        }

        this.snowTerrainGpuTilesByLongKey.clear();
        this.snowTerrainGpuTiles.clear();
        if (this.uniformBuffer != null) {
            this.uniformBuffer.close();
        }

        if (this.uniformStaging != null) {
            MemoryUtil.memFree(this.uniformStaging);
        }

        this.uniformBuffer = null;
        this.uniformStaging = null;
        this.uniformCapacity = 0;
    }
}