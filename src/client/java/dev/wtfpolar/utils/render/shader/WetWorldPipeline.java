package dev.wtfpolar.utils.render.shader;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryUtil;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class WetWorldPipeline {

    private static final int UNIFORM_SIZE = 256;

    private static final RenderPipeline PIPELINE = RenderPipelines.register(
            RenderPipeline.builder(RenderPipelines.TRANSFORMS_AND_PROJECTION_SNIPPET)
                    .withLocation(Identifier.of("client", "pipeline/wet_world"))
                    .withVertexShader(Identifier.of("client", "core/wet_world"))
                    .withFragmentShader(Identifier.of("client", "core/wet_world"))
                    .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
                    .withUniform("WetWorldData", UniformType.UNIFORM_BUFFER)
                    .withSampler("InSampler")
                    .withSampler("DepthSampler")
                    .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
                    .withDepthWrite(false)
                    .withCull(false)
                    .build()
    );

    private GpuBuffer dummyVertexBuffer;
    private GpuBuffer uniformBuffer;
    private ByteBuffer uniformData;
    private boolean initialized;

    private void ensureInitialized() {
        if (initialized) return;

        uniformData = MemoryUtil.memAlloc(UNIFORM_SIZE);

        ByteBuffer dummy = MemoryUtil.memAlloc(4);
        dummy.putInt(0).flip();
        dummyVertexBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:wet_world_dummy_vertex",
                GpuBuffer.USAGE_VERTEX,
                dummy
        );
        MemoryUtil.memFree(dummy);

        uniformBuffer = RenderSystem.getDevice().createBuffer(
                () -> "client:wet_world_uniform",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST,
                UNIFORM_SIZE
        );
        initialized = true;
    }

    public void render(
            GpuTextureView targetView,
            GpuTextureView colorView,
            GpuTextureView depthView,
            Matrix4f viewProj,
            Matrix4f invViewProj,
            float camX, float camY, float camZ,
            float skyR, float skyG, float skyB,
            float sunX, float sunY, float sunZ,
            float reflectivity,
            float wetness,
            float gloss,
            float steps
    ) {
        ensureInitialized();
        writeUniforms(viewProj, invViewProj, camX, camY, camZ, skyR, skyG, skyB, sunX, sunY, sunZ, reflectivity, wetness, gloss, steps);

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        GpuBufferSlice slice = uniformBuffer.slice(0L, UNIFORM_SIZE);
        encoder.writeToBuffer(slice, uniformData);

        try (RenderPass pass = encoder.createRenderPass(
                () -> "client:wet_world",
                targetView,
                OptionalInt.empty()
        )) {
            pass.setPipeline(PIPELINE);
            pass.setVertexBuffer(0, dummyVertexBuffer);
            pass.bindTexture("InSampler", colorView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
            pass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
            pass.setUniform("WetWorldData", slice);
            pass.draw(0, 6);
        } catch (Exception ignored) {
        }
    }

    private void writeUniforms(
            Matrix4f viewProj, Matrix4f invViewProj,
            float camX, float camY, float camZ,
            float skyR, float skyG, float skyB,
            float sunX, float sunY, float sunZ,
            float reflectivity, float wetness, float gloss, float steps
    ) {
        uniformData.clear();

        putMatrix(uniformData, viewProj);
        putMatrix(uniformData, invViewProj);

        uniformData.putFloat(camX).putFloat(camY).putFloat(camZ).putFloat(0.0f);
        uniformData.putFloat(skyR).putFloat(skyG).putFloat(skyB).putFloat(0.0f);
        uniformData.putFloat(sunX).putFloat(sunY).putFloat(sunZ).putFloat(0.0f);

        uniformData.putFloat(reflectivity).putFloat(wetness).putFloat(0.35f).putFloat(gloss);

        uniformData.putFloat(steps).putFloat(0.98f).putFloat(24.0f).putFloat(1.0f);

        uniformData.putFloat((System.currentTimeMillis() % 3_600_000L) / 1000.0f).putFloat(0.0f).putFloat(0.0f).putFloat(0.0f);

        while (uniformData.position() < UNIFORM_SIZE) {
            uniformData.put((byte) 0);
        }
        uniformData.flip();
    }

    private static void putMatrix(ByteBuffer buffer, Matrix4f matrix) {
        buffer.putFloat(matrix.m00()).putFloat(matrix.m01()).putFloat(matrix.m02()).putFloat(matrix.m03());
        buffer.putFloat(matrix.m10()).putFloat(matrix.m11()).putFloat(matrix.m12()).putFloat(matrix.m13());
        buffer.putFloat(matrix.m20()).putFloat(matrix.m21()).putFloat(matrix.m22()).putFloat(matrix.m23());
        buffer.putFloat(matrix.m30()).putFloat(matrix.m31()).putFloat(matrix.m32()).putFloat(matrix.m33());
    }

    public void close() {
        if (uniformBuffer != null) { uniformBuffer.close(); uniformBuffer = null; }
        if (dummyVertexBuffer != null) { dummyVertexBuffer.close(); dummyVertexBuffer = null; }
        if (uniformData != null) { MemoryUtil.memFree(uniformData); uniformData = null; }
        initialized = false;
    }
}
