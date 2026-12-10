package dev.wtfpolar.utils.render.shader;

import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTexture;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.textures.TextureFormat;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import net.minecraft.client.render.Camera;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class WetWorldRenderer {

    private static WetWorldRenderer instance;

    private final MinecraftClient mc = MinecraftClient.getInstance();

    private final WetWorldPipeline pipeline = new WetWorldPipeline();

    private GpuTexture colorTexture;
    private GpuTextureView colorTextureView;
    private GpuTexture depthTexture;
    private GpuTextureView depthTextureView;

    private int lastWidth;
    private int lastHeight;

    private static volatile float sunAngle;
    private static volatile int skyColor = 0x78A7FF;

    private WetWorldRenderer() {
    }

    public static WetWorldRenderer getInstance() {
        if (instance == null) {
            instance = new WetWorldRenderer();
        }
        return instance;
    }

    public static void captureSky(float angle, int color) {
        sunAngle = angle;
        skyColor = color;
    }

    public void render(Matrix4f positionMatrix, Matrix4f projectionMatrix,
                       float reflectivity, float wetness, float steps) {
        if (mc.world == null) return;

        Camera camera = mc.gameRenderer.getCamera();
        if (camera == null || !camera.isReady()) return;

        Framebuffer fb = mc.getFramebuffer();
        if (fb == null || fb.getColorAttachment() == null || fb.getDepthAttachment() == null
                || fb.getColorAttachmentView() == null) return;

        int widthPx = fb.textureWidth;
        int heightPx = fb.textureHeight;
        ensureTextures(widthPx, heightPx);
        if (colorTextureView == null || depthTextureView == null) return;

        CommandEncoder encoder = RenderSystem.getDevice().createCommandEncoder();
        encoder.copyTextureToTexture(fb.getColorAttachment(), colorTexture, 0, 0, 0, 0, 0, widthPx, heightPx);
        encoder.copyTextureToTexture(fb.getDepthAttachment(), depthTexture, 0, 0, 0, 0, 0, widthPx, heightPx);

        Matrix4f viewProj = new Matrix4f(projectionMatrix).mul(positionMatrix);
        Matrix4f invViewProj = new Matrix4f(viewProj).invert();

        Vec3d camPos = camera.getCameraPos();

        int c = skyColor;
        float skyR = ((c >> 16) & 0xFF) / 255.0f;
        float skyG = ((c >> 8) & 0xFF) / 255.0f;
        float skyB = (c & 0xFF) / 255.0f;

        float angle = sunAngle;
        float sunX = -MathHelper.sin(angle);
        float sunY = MathHelper.cos(angle);
        float sunZ = 0.0f;

        boolean hasSky = mc.world.getDimension().hasSkyLight();

        pipeline.render(
                fb.getColorAttachmentView(),
                colorTextureView,
                depthTextureView,
                viewProj,
                invViewProj,
                (float) camPos.x, (float) camPos.y, (float) camPos.z,
                skyR, skyG, skyB,
                sunX, sunY, sunZ,
                reflectivity,
                wetness,
                hasSky ? 0.45f : 0.0f,
                steps
        );
    }

    private void ensureTextures(int width, int height) {
        if (colorTexture != null && width == lastWidth && height == lastHeight) return;

        cleanupTextures();

        colorTexture = RenderSystem.getDevice().createTexture(
                () -> "client:wet_world_color_copy",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.RGBA8,
                width, height, 1, 1
        );
        colorTextureView = RenderSystem.getDevice().createTextureView(colorTexture);

        depthTexture = RenderSystem.getDevice().createTexture(
                () -> "client:wet_world_depth_copy",
                GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING,
                TextureFormat.DEPTH32,
                width, height, 1, 1
        );
        depthTextureView = RenderSystem.getDevice().createTextureView(depthTexture);

        lastWidth = width;
        lastHeight = height;
    }

    private void cleanupTextures() {
        if (colorTextureView != null) { colorTextureView.close(); colorTextureView = null; }
        if (colorTexture != null) { colorTexture.close(); colorTexture = null; }
        if (depthTextureView != null) { depthTextureView.close(); depthTextureView = null; }
        if (depthTexture != null) { depthTexture.close(); depthTexture = null; }
    }

    public void close() {
        cleanupTextures();
        pipeline.close();
    }
}
