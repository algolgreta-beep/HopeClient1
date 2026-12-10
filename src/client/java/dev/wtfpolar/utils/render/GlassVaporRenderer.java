package dev.wtfpolar.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.*;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class GlassVaporRenderer implements AutoCloseable {
    public static final int MAX_ELEMENTS = 240;
    public static final int UNIFORM_FLOATS = 16 + MAX_ELEMENTS * 16;
    private static final int UNIFORM_BYTES = UNIFORM_FLOATS * Float.BYTES;
    private static final Logger LOGGER = LoggerFactory.getLogger("GlassVapor");
    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("client", "pipeline/glass_vapor"))
            .withVertexShader(Identifier.of("client", "core/glass_vapor"))
            .withFragmentShader(Identifier.of("client", "core/glass_vapor"))
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("Vapor", UniformType.UNIFORM_BUFFER)
            .withSampler("Scene").withSampler("DepthSampler")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());
    private GpuTexture color, depth;
    private GpuTextureView colorView, depthView;
    private GpuBuffer uniform, dummyVertex;
    private int width, height;
    private boolean failed;

    public void render(Framebuffer target, float[] values) {
        if (failed || target.getColorAttachment() == null || target.getDepthAttachment() == null
                || target.getColorAttachmentView() == null || target.textureWidth <= 0 || target.textureHeight <= 0) return;
        try {
            ensureResources(target);
            CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
            encoder.copyTextureToTexture(target.getColorAttachment(), color, 0, 0, 0, 0, 0, width, height);
            encoder.copyTextureToTexture(target.getDepthAttachment(), depth, 0, 0, 0, 0, 0, width, height);
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer bytes = stack.malloc(UNIFORM_BYTES);
                for (int i = 0; i < UNIFORM_FLOATS; i++) bytes.putFloat(values[i]);
                bytes.flip();
                encoder.writeToBuffer(uniform.slice(), bytes);
            }
            try (RenderPass pass = encoder.createRenderPass(() -> "client:glass_vapor",
                    target.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(PIPELINE);
                pass.setVertexBuffer(0, dummyVertex);
                pass.bindTexture("Scene", colorView, RenderSystem.getSamplerCache().get(FilterMode.LINEAR));
                pass.bindTexture("DepthSampler", depthView, RenderSystem.getSamplerCache().get(FilterMode.NEAREST));
                pass.setUniform("Vapor", uniform);
                pass.draw(0, 6);
            }
        } catch (RuntimeException exception) {
            close();
            failed = true;
            LOGGER.error("Glass Vapor disabled until reset after a rendering error", exception);
        }
    }

    private void ensureResources(Framebuffer target) {
        var device = RenderSystem.getDevice();
        if (uniform == null) {
            uniform = device.createBuffer(() -> "client:glass_vapor_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM_BYTES);
            dummyVertex = device.createBuffer(() -> "client:glass_vapor_vertex", GpuBuffer.USAGE_VERTEX, 4);
        }
        if (color != null && width == target.textureWidth && height == target.textureHeight) return;
        closeTextures();
        width = target.textureWidth; height = target.textureHeight;
        int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING;
        color = device.createTexture(() -> "client:glass_vapor_color", usage,
                target.getColorAttachment().getFormat(), width, height, 1, 1);
        colorView = device.createTextureView(color);
        depth = device.createTexture(() -> "client:glass_vapor_depth", usage,
                target.getDepthAttachment().getFormat(), width, height, 1, 1);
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
        if (dummyVertex != null) { dummyVertex.close(); dummyVertex = null; }
        failed = false;
    }
}
