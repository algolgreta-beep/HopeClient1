package dev.wtfpolar.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.*;
import com.mojang.blaze3d.textures.*;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.*;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.joml.Matrix4f;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class JumpShockwaveRenderer implements AutoCloseable {
    private static final Logger LOGGER = LoggerFactory.getLogger("JumpShockwave");
    private static final int UNIFORM_BYTES = 128;
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("client", "pipeline/jump_shockwave"))
            .withVertexShader(Identifier.of("client", "core/jump_shockwave"))
            .withFragmentShader(Identifier.of("client", "core/jump_shockwave"))
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("Shockwave", UniformType.UNIFORM_BUFFER)
            .withSampler("Scene").withSampler("DepthSampler")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());
    private GpuTexture color, depth;
    private GpuTextureView colorView, depthView;
    private GpuBuffer uniform, vertex;
    private int width, height;
    private boolean failed;

    public void render(Framebuffer target, Matrix4f inverse, float x, float y, float z,
                       float radius, float thickness, int argb, float intensity, float strength) {
        if (failed || target == null || target.getColorAttachment() == null ||
                target.getDepthAttachment() == null || target.getColorAttachmentView() == null ||
                target.textureWidth <= 0 || target.textureHeight <= 0) return;
        try {
            ensure(target);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(target.getColorAttachment(), color, 0, 0, 0, 0, 0, width, height);
            encoder.copyTextureToTexture(target.getDepthAttachment(), depth, 0, 0, 0, 0, 0, width, height);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer data = stack.malloc(UNIFORM_BYTES);
                float[] matrix = new float[16];
                inverse.get(matrix);
                for (float value : matrix) data.putFloat(value);
                data.putFloat(x).putFloat(y).putFloat(z).putFloat(radius);
                data.putFloat(thickness).putFloat(strength).putFloat(0).putFloat(0);
                data.putFloat(((argb >> 16) & 255) / 255f).putFloat(((argb >> 8) & 255) / 255f)
                        .putFloat((argb & 255) / 255f).putFloat(((argb >>> 24) & 255) / 255f * intensity);
                data.flip();
                encoder.writeToBuffer(uniform.slice(), data);
            }
            try (RenderPass pass = encoder.createRenderPass(() -> "client:jump_shockwave",
                    target.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(PIPELINE);
                pass.setVertexBuffer(0, vertex);
                pass.bindTexture("Scene", colorView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                pass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                pass.setUniform("Shockwave", uniform);
                pass.draw(0, 6);
            }
        } catch (RuntimeException exception) {
            close();
            failed = true;
            LOGGER.error("Jump shockwave disabled after rendering error", exception);
        }
    }

    private void ensure(Framebuffer target) {
        var device = RenderSystem.getDevice();
        if (uniform == null) {
            uniform = device.createBuffer(() -> "client:jump_shockwave_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM_BYTES);
            vertex = device.createBuffer(() -> "client:jump_shockwave_vertex", GpuBuffer.USAGE_VERTEX, 4);
        }
        if (color != null && width == target.textureWidth && height == target.textureHeight) return;
        closeTextures();
        width = target.textureWidth; height = target.textureHeight;
        int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
        color = device.createTexture(() -> "client:jump_shockwave_color", usage,
                target.getColorAttachment().getFormat(), width, height, 1, 1);
        depth = device.createTexture(() -> "client:jump_shockwave_depth", usage,
                target.getDepthAttachment().getFormat(), width, height, 1, 1);
        colorView = device.createTextureView(color);
        depthView = device.createTextureView(depth);
    }
    private void closeTextures() {
        if (colorView != null) { colorView.close(); colorView = null; }
        if (depthView != null) { depthView.close(); depthView = null; }
        if (color != null) { color.close(); color = null; }
        if (depth != null) { depth.close(); depth = null; }
        width = height = 0;
    }
    @Override public void close() {
        closeTextures();
        if (uniform != null) { uniform.close(); uniform = null; }
        if (vertex != null) { vertex.close(); vertex = null; }
        failed = false;
    }
}
