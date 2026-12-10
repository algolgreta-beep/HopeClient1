package dev.wtfpolar.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.util.Identifier;
import org.lwjgl.system.MemoryStack;

import java.nio.ByteBuffer;
import java.util.OptionalInt;

public final class ShaderHandsRenderer implements AutoCloseable {

    private static final RenderPipeline PIPELINE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("client", "pipeline/shader_hands"))
            .withVertexShader(Identifier.of("client", "core/shader_hands"))
            .withFragmentShader(Identifier.of("client", "core/shader_hands"))
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withUniform("HandsData", UniformType.UNIFORM_BUFFER)
            .withSampler("Before").withSampler("After").withSampler("Blurred")
            .withSampler("DepthBefore").withSampler("DepthAfter")
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
            .withDepthWrite(false).withCull(false).build());

    private static final int UNIFORM_BYTES = 12 * Float.BYTES;
    private static final ShaderHandsRenderer INSTANCE = new ShaderHandsRenderer();

    public static ShaderHandsRenderer get() {
        return INSTANCE;
    }

    private GpuTexture before, after, depthBefore, depthAfter;
    private GpuTextureView beforeView, afterView, depthBeforeView, depthAfterView;
    private GpuBuffer uniform, dummyVertex;
    private KawaseBlurPipeline blur;
    private int width, height;
    private boolean captured, failed;

    public void captureBefore() {
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        if (failed || !valid(fb)) return;
        try {
            ensure(fb);
            CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
            enc.copyTextureToTexture(fb.getColorAttachment(), before, 0, 0, 0, 0, 0, width, height);
            enc.copyTextureToTexture(fb.getDepthAttachment(), depthBefore, 0, 0, 0, 0, 0, width, height);
            captured = true;
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    public void renderAfter(int mode, int rgb, float power, boolean natural) {
        Framebuffer fb = MinecraftClient.getInstance().getFramebuffer();
        if (failed || !captured || !valid(fb) || fb.textureWidth != width || fb.textureHeight != height) {
            captured = false;
            return;
        }
        captured = false;
        try {
            CommandEncoder enc = RenderSystem.getDevice().createCommandEncoder();
            enc.copyTextureToTexture(fb.getColorAttachment(), after, 0, 0, 0, 0, 0, width, height);
            enc.copyTextureToTexture(fb.getDepthAttachment(), depthAfter, 0, 0, 0, 0, 0, width, height);

            GpuTextureView blurred = beforeView;
            if (mode == 0) {
                if (blur == null) blur = new KawaseBlurPipeline();
                GpuTextureView b = blur.blur(before, beforeView, width, height, 3, 2.5f + power * 2.5f);
                if (b != null) blurred = b;
            }

            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer buf = stack.malloc(UNIFORM_BYTES);
                buf.putFloat(width).putFloat(height)
                        .putFloat((System.currentTimeMillis() % 1_000_000L) / 1000f).putFloat(mode);
                buf.putFloat(((rgb >> 16) & 255) / 255f).putFloat(((rgb >> 8) & 255) / 255f)
                        .putFloat((rgb & 255) / 255f).putFloat(power);
                buf.putFloat(natural ? 1f : 0f).putFloat(0f).putFloat(0f).putFloat(0f);
                buf.flip();
                enc.writeToBuffer(uniform.slice(), buf);
            }

            var linear = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
            var nearest = RenderSystem.getSamplerCache().get(FilterMode.NEAREST);
            try (RenderPass pass = enc.createRenderPass(() -> "client:shader_hands",
                    fb.getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(PIPELINE);
                pass.setVertexBuffer(0, dummyVertex);
                pass.bindTexture("Before", beforeView, linear);
                pass.bindTexture("After", afterView, linear);
                pass.bindTexture("Blurred", blurred, linear);
                pass.bindTexture("DepthBefore", depthBeforeView, nearest);
                pass.bindTexture("DepthAfter", depthAfterView, nearest);
                pass.setUniform("HandsData", uniform);
                pass.draw(0, 6);
            }
        } catch (RuntimeException e) {
            fail(e);
        }
    }

    private static boolean valid(Framebuffer fb) {
        return fb != null && fb.getColorAttachment() != null && fb.getDepthAttachment() != null
                && fb.getColorAttachmentView() != null && fb.textureWidth > 0 && fb.textureHeight > 0;
    }

    private void ensure(Framebuffer fb) {
        var device = RenderSystem.getDevice();
        if (uniform == null) {
            uniform = device.createBuffer(() -> "client:shader_hands_uniform",
                    GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, UNIFORM_BYTES);
            dummyVertex = device.createBuffer(() -> "client:shader_hands_vertex", GpuBuffer.USAGE_VERTEX, 4);
        }
        if (before != null && width == fb.textureWidth && height == fb.textureHeight) return;
        closeTextures();
        width = fb.textureWidth;
        height = fb.textureHeight;
        int usage = GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING | GpuTexture.USAGE_RENDER_ATTACHMENT;
        var cf = fb.getColorAttachment().getFormat();
        var df = fb.getDepthAttachment().getFormat();
        before = device.createTexture(() -> "client:hands_before", usage, cf, width, height, 1, 1);
        after = device.createTexture(() -> "client:hands_after", usage, cf, width, height, 1, 1);
        depthBefore = device.createTexture(() -> "client:hands_depth_before", usage, df, width, height, 1, 1);
        depthAfter = device.createTexture(() -> "client:hands_depth_after", usage, df, width, height, 1, 1);
        beforeView = device.createTextureView(before);
        afterView = device.createTextureView(after);
        depthBeforeView = device.createTextureView(depthBefore);
        depthAfterView = device.createTextureView(depthAfter);
    }

    private void fail(RuntimeException e) {
        close();
        failed = true;
        org.slf4j.LoggerFactory.getLogger("ShaderHands").error("ShaderHands disabled after a render error", e);
    }

    private void closeTextures() {
        for (GpuTextureView v : new GpuTextureView[]{beforeView, afterView, depthBeforeView, depthAfterView})
            if (v != null) v.close();
        for (GpuTexture t : new GpuTexture[]{before, after, depthBefore, depthAfter})
            if (t != null) t.close();
        beforeView = afterView = depthBeforeView = depthAfterView = null;
        before = after = depthBefore = depthAfter = null;
        width = height = 0;
    }

    @Override
    public void close() {
        closeTextures();
        if (blur != null) { blur.close(); blur = null; }
        if (uniform != null) { uniform.close(); uniform = null; }
        if (dummyVertex != null) { dummyVertex.close(); dummyVertex = null; }
        captured = false;
        failed = false;
    }
}
