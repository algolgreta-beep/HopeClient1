package dev.wtfpolar.utils.render;

import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.Framebuffer;
import dev.wtfpolar.theme.ThemeColor;

public class ScreenBlur {

    private static final KawaseBlurPipeline pipeline = new KawaseBlurPipeline();

    private static GpuTextureView blurredView = null;
    private static int cachedWidth = 0;
    private static int cachedHeight = 0;
    private static long lastCaptureNanos = 0L;

    private static boolean blurAllowed = true;

    public static boolean isBlurAllowed() {
        return blurAllowed;
    }

    public static void setBlurAllowed(boolean allowed) {
        blurAllowed = allowed;
        if (!allowed) {
            usedThisFrame = false;
            usedLastFrame = false;
            blurredView = null;
        }
    }

    private static boolean usedThisFrame = false;
    private static boolean usedLastFrame = true;

    public static void markUsed() {
        usedThisFrame = true;
    }

    public static void frame() {
        if (!blurAllowed) {
            blurredView = null;
            usedThisFrame = false;
            usedLastFrame = false;
            return;
        }

        boolean wanted = usedThisFrame || usedLastFrame;
        usedLastFrame = usedThisFrame;
        usedThisFrame = false;

        if (!wanted) {
            blurredView = null;
            return;
        }

        int strength = ThemeColor.getBlur();
        doCapture(3, 2);
    }

    public static void capture() {
        if (!blurAllowed) return;
        usedLastFrame = true;
        int strength = ThemeColor.getBlur();
        doCapture(3, 2);
    }

    public static void capture(int size) {
        if (!blurAllowed) return;
        usedLastFrame = true;
        doCapture(size, size);
    }

    public static void captureForced(int size) {
        usedLastFrame = true;
        doCapture(size, size);
    }

    public static boolean capturedWithin(long millis) {
        return lastCaptureNanos != 0L
                && System.nanoTime() - lastCaptureNanos < millis * 1_000_000L;
    }

    private static void doCapture(int iterations, float offset) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        Framebuffer fb = mc.getFramebuffer();
        if (fb == null) return;

        DrawBatcher.flushPending();

        try {
            var colorAttachment = fb.getColorAttachment();
            var colorAttachmentView = fb.getColorAttachmentView();
            if (colorAttachment == null || colorAttachmentView == null) {
                blurredView = null;
                return;
            }

            int w = fb.textureWidth;
            int h = fb.textureHeight;
            if (w <= 0 || h <= 0) {
                blurredView = null;
                return;
            }

            blurredView = pipeline.blur(colorAttachment, colorAttachmentView, w, h, iterations, offset);
            if (blurredView != null) {
                cachedWidth = w;
                cachedHeight = h;
                lastCaptureNanos = System.nanoTime();
            }
        } catch (Exception e) {
            blurredView = null;
        }
    }

    public static boolean isReady() {
        return blurredView != null;
    }

    public static GpuTextureView getBlurredView() {
        return blurredView;
    }

    public static int getCachedWidth() {
        return cachedWidth;
    }

    public static int getCachedHeight() {
        return cachedHeight;
    }

    public static void invalidate() {
        blurredView = null;
    }

    public static void close() {
        blurredView = null;
        pipeline.close();
    }
}
