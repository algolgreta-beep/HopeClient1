package dev.wtfpolar.utils.render;

import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.gl.GpuSampler;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gl.SimpleFramebuffer;
import net.minecraft.client.gl.UniformType;
import net.minecraft.client.render.OutputTarget;
import net.minecraft.client.render.VertexFormats;
import net.minecraft.client.texture.AbstractTexture;
import net.minecraft.util.Identifier;

import java.util.OptionalInt;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL20;

public final class CloneTrailEffects implements AutoCloseable {
    public static final Identifier SCENE_TEXTURE = Identifier.of("client", "dynamic/clone_trails_scene");
    private static final RenderPipeline COMPOSITE = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("client", "pipeline/clone_trails_composite"))
            .withVertexShader(Identifier.of("client", "core/clone_trails_composite"))
            .withFragmentShader(Identifier.of("client", "core/clone_trails_composite"))
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withSampler("Glow").withSampler("Core")
            .withUniform("CloneTrailColor", UniformType.UNIFORM_BUFFER)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false)
            .withCull(false).withBlend(BlendFunction.LIGHTNING).build());

    private static final RenderPipeline BLUR = RenderPipelines.register(RenderPipeline.builder()
            .withLocation(Identifier.of("client", "pipeline/clone_trails_gaussian"))
            .withVertexShader(Identifier.of("client", "core/clone_trails_composite"))
            .withFragmentShader(Identifier.of("client", "core/clone_trails_blur"))
            .withVertexFormat(VertexFormats.EMPTY, VertexFormat.DrawMode.TRIANGLES)
            .withSampler("Source").withUniform("CloneTrailBlur", UniformType.UNIFORM_BUFFER)
            .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST).withDepthWrite(false).withCull(false).build());
    private final Framebuffer[] blurTargets = new Framebuffer[2];
    private final GpuBuffer[] blurUniforms = new GpuBuffer[2];
    private final SceneTexture borrowedScene = new SceneTexture();
    public final OutputTarget bloomOutput = new OutputTarget("clone_trails_bloom", () -> this.bloomTarget);
    private Framebuffer bloomTarget;
    private GpuTexture scene;
    private GpuTextureView sceneView;
    private GpuBuffer dummy;
    private GpuBuffer colorUniform;
    private int width;
    private int height;
    private boolean registered;

    public boolean prepare() {
        MinecraftClient client = MinecraftClient.getInstance();
        Framebuffer main = client.getFramebuffer();
        if (main == null || main.getColorAttachment() == null || main.getDepthAttachment() == null
                || main.textureWidth <= 0 || main.textureHeight <= 0) return false;
        var device = RenderSystem.getDevice();
        if (scene == null || width != main.textureWidth || height != main.textureHeight) {
            closeTargets();
            width = main.textureWidth;
            height = main.textureHeight;
            scene = device.createTexture(() -> "client:clone_trails_scene",
                    GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                    main.getColorAttachment().getFormat(), width, height, 1, 1);
            sceneView = device.createTextureView(scene);
            bloomTarget = new SimpleFramebuffer("clone_trails_bloom", width, height, true);
            for (int i = 0; i < 2; i++) {
                blurTargets[i] = new SimpleFramebuffer("clone_trails_gaussian_" + i,
                        Math.max(1, width / 2), Math.max(1, height / 2), false);
            }
        }
        if (dummy == null) dummy = device.createBuffer(() -> "clone_trails_fullscreen", GpuBuffer.USAGE_VERTEX, 4);
        if (colorUniform == null) {
            colorUniform = device.createBuffer(() -> "clone_trails_color", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
            for (int i = 0; i < 2; i++) {
                blurUniforms[i] = device.createBuffer(() -> "clone_trails_blur_step",
                        GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 16);
            }
        }
        if (!registered) {
            client.getTextureManager().registerTexture(SCENE_TEXTURE, borrowedScene);
            registered = true;
        }
        var encoder = device.createCommandEncoder();
        encoder.copyTextureToTexture(main.getColorAttachment(), scene, 0, 0, 0, 0, 0, width, height);
        bloomTarget.copyDepthFrom(main);
        encoder.clearColorTexture(bloomTarget.getColorAttachment(), 0);
        return true;
    }

    public void drawMask(Runnable draw) {
        bloomTarget.copyDepthFrom(MinecraftClient.getInstance().getFramebuffer());
        if (!(RenderSystem.getDevice() instanceof net.minecraft.client.gl.GlBackend)) {
            draw.run();
            return;
        }
        int rgb = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_RGB);
        int alpha = GL11.glGetInteger(GL20.GL_BLEND_EQUATION_ALPHA);
        try {
            GL20.glBlendEquationSeparate(GL14.GL_MAX, GL14.GL_MAX);
            draw.run();
        } finally {
            GL20.glBlendEquationSeparate(rgb, alpha);
        }
    }

    public void composite(int tint, float strength) {
        if (bloomTarget == null) return;
        var main = MinecraftClient.getInstance().getFramebuffer();
        var sampler = RenderSystem.getSamplerCache().get(FilterMode.LINEAR);
        var encoder = RenderSystem.getDevice().createCommandEncoder();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            var color = stack.malloc(16);
            color.putFloat((tint >> 16 & 255) / 255f).putFloat((tint >> 8 & 255) / 255f)
                    .putFloat((tint & 255) / 255f).putFloat(strength).flip();
            encoder.writeToBuffer(colorUniform.slice(), color);
            for (int i = 0; i < 2; i++) {
                var step = stack.malloc(16);
                step.putFloat(i == 0 ? 0.0044f * height / width : 0).putFloat(i == 1 ? 0.0044f : 0)
                        .putFloat(0).putFloat(0).flip();
                encoder.writeToBuffer(blurUniforms[i].slice(), step);
            }
        }
        GpuTextureView source = bloomTarget.getColorAttachmentView();
        for (int i = 0; i < 4; i++) {
            int target = i % 2;
            try (var pass = encoder.createRenderPass(() -> "clone_trails_gaussian",
                    blurTargets[target].getColorAttachmentView(), OptionalInt.empty())) {
                pass.setPipeline(BLUR);
                pass.setVertexBuffer(0, dummy);
                pass.bindTexture("Source", source, sampler);
                pass.setUniform("CloneTrailBlur", blurUniforms[target]);
                pass.draw(0, 6);
            }
            source = blurTargets[target].getColorAttachmentView();
        }
        try (var pass = RenderSystem.getDevice().createCommandEncoder().createRenderPass(
                () -> "client:clone_trails_bloom_composite", main.getColorAttachmentView(), OptionalInt.empty())) {
            pass.setPipeline(COMPOSITE);
            pass.setVertexBuffer(0, dummy);
            pass.bindTexture("Glow", source, sampler);
            pass.bindTexture("Core", bloomTarget.getColorAttachmentView(), sampler);
            pass.setUniform("CloneTrailColor", colorUniform);
            pass.draw(0, 6);
        }
    }

    private void closeTargets() {
        if (sceneView != null) { sceneView.close(); sceneView = null; }
        if (scene != null) { scene.close(); scene = null; }
        if (bloomTarget != null) { bloomTarget.delete(); bloomTarget = null; }
        for (int i = 0; i < 2; i++) {
            if (blurTargets[i] != null) { blurTargets[i].delete(); blurTargets[i] = null; }
        }
        width = height = 0;
    }

    @Override
    public void close() {
        if (registered) {
            MinecraftClient.getInstance().getTextureManager().destroyTexture(SCENE_TEXTURE);
            registered = false;
        }
        closeTargets();
        if (colorUniform != null) { colorUniform.close(); colorUniform = null; }
        for (int i = 0; i < 2; i++) {
            if (blurUniforms[i] != null) { blurUniforms[i].close(); blurUniforms[i] = null; }
        }
        if (dummy != null) { dummy.close(); dummy = null; }
    }

    private final class SceneTexture extends AbstractTexture {
        @Override public GpuTexture getGlTexture() { return scene; }
        @Override public GpuTextureView getGlTextureView() { return sceneView; }
        @Override public GpuSampler getSampler() { return RenderSystem.getSamplerCache().get(FilterMode.LINEAR); }
        @Override public void close() { }
    }
}
