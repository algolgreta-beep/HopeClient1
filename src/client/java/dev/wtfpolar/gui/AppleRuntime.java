package dev.wtfpolar.gui;

import net.minecraft.client.MinecraftClient;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.system.MemoryStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.wtfpolar.Client;
import dev.wtfpolar.gui.gfx.Renderer2D;
import dev.wtfpolar.gui.input.InputHooks;
import dev.wtfpolar.module.impl.display.ClickGui;
import dev.wtfpolar.utils.render.Draw;
import dev.wtfpolar.utils.render.ScreenBlur;

import java.io.IOException;
import java.nio.DoubleBuffer;
import java.nio.IntBuffer;

public final class AppleRuntime {
    public static final Logger LOGGER = LoggerFactory.getLogger("Apple/GUI");

    private static Renderer2D renderer;
    private static AppleClickGui gui;
    private static boolean failed;
    private static boolean inputInstalled;
    private static boolean wantOpen;
    private static int frames;
    private static long lastNanos;
    private static float userScale = 1f;
    private static final dev.wtfpolar.gui.gfx.ShatterFx shatter = new dev.wtfpolar.gui.gfx.ShatterFx();
    private static boolean wasOpen;

    private AppleRuntime() {
    }

    public static void setUiScale(float scale) {
        userScale = scale <= 0f ? 1f : scale;
    }

    public static void onPresent() {
        if (failed) {
            return;
        }
        try {
            frame();
        } catch (Throwable t) {
            failed = true;
            LOGGER.error("Apple GUI overlay disabled after an error", t);
        }
    }

    private static void frame() throws IOException {
        long window = GLFW.glfwGetCurrentContext();
        if (window == 0L) {
            return;
        }
        if (!inputInstalled) {
            if (++frames > 60) {
                InputHooks.install(window);
                inputInstalled = true;
            }
            return;
        }
        if (wantOpen) {
            wantOpen = false;
            ensureInit();
            gui.open();
        }
        if (gui == null) {
            return;
        }
        var currentScreen = MinecraftClient.getInstance().currentScreen;
        if (currentScreen instanceof dev.wtfpolar.screen.AppleAutoBuyScreen
                || currentScreen instanceof dev.wtfpolar.screen.AutoBuyFiltersScreen) {
            if (gui.isOpen()) gui.close();
            gui.hideNow();
            wasOpen = false;
            lastNanos = 0L;
            return;
        }
        if (gui.isOpen() && AppleScreen.active == null) {
            gui.close();
        }
        boolean justClosed = wasOpen && !gui.isOpen() && gui.isVisible();
        wasOpen = gui.isOpen();
        if (justClosed) {
            captureShatter(window);
        }
        if (shatter.active()) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                IntBuffer fw = stack.mallocInt(1);
                IntBuffer fh = stack.mallocInt(1);
                GLFW.glfwGetFramebufferSize(window, fw, fh);
                long now = System.nanoTime();
                float sdt = shatterNanos == 0L ? 1f / 60f : Math.min(0.05f, (now - shatterNanos) / 1.0e9f);
                shatterNanos = now;
                shatter.render(fw.get(0), fh.get(0), sdt);
            }
        } else {
            shatterNanos = 0L;
        }
        if (!gui.isVisible()) {
            lastNanos = 0L;
            return;
        }
        applyModuleScale();

        long now = System.nanoTime();
        float dt = lastNanos == 0L ? 1f / 60f : Math.min(0.1f, (now - lastNanos) / 1.0e9f);
        lastNanos = now;

        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer fw = stack.mallocInt(1);
            IntBuffer fh = stack.mallocInt(1);
            IntBuffer ww = stack.mallocInt(1);
            IntBuffer wh = stack.mallocInt(1);
            DoubleBuffer cx = stack.mallocDouble(1);
            DoubleBuffer cy = stack.mallocDouble(1);
            GLFW.glfwGetFramebufferSize(window, fw, fh);
            GLFW.glfwGetWindowSize(window, ww, wh);
            GLFW.glfwGetCursorPos(window, cx, cy);
            int fbW = fw.get(0);
            int fbH = fh.get(0);
            if (fbW <= 0 || fbH <= 0 || ww.get(0) <= 0 || wh.get(0) <= 0) {
                return;
            }
            float mxPx = (float) (cx.get(0) * fbW / ww.get(0));
            float myPx = (float) (cy.get(0) * fbH / wh.get(0));

            drawBackdropBlur(fbW, fbH);
            renderer.begin(fbW, fbH, AppleClickGui.DW, AppleClickGui.DH, computeUiScale() * userScale);
            try {
                gui.render(renderer, dt, mxPx, myPx);
            } finally {
                renderer.end();
            }
        }
    }

    private static long shatterNanos;

    private static void captureShatter(long window) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer fw = stack.mallocInt(1);
            IntBuffer fh = stack.mallocInt(1);
            IntBuffer ww = stack.mallocInt(1);
            IntBuffer wh = stack.mallocInt(1);
            DoubleBuffer cx = stack.mallocDouble(1);
            DoubleBuffer cy = stack.mallocDouble(1);
            GLFW.glfwGetFramebufferSize(window, fw, fh);
            GLFW.glfwGetWindowSize(window, ww, wh);
            GLFW.glfwGetCursorPos(window, cx, cy);
            int fbW = fw.get(0), fbH = fh.get(0);
            if (fbW <= 0 || fbH <= 0 || ww.get(0) <= 0 || wh.get(0) <= 0) return;
            float mxPx = (float) (cx.get(0) * fbW / ww.get(0));
            float myPx = (float) (cy.get(0) * fbH / wh.get(0));
            int fbo = shatter.beginCapture(fbW, fbH);
            if (fbo < 0) return;
            renderer.setTarget(fbo);
            renderer.begin(fbW, fbH, AppleClickGui.DW, AppleClickGui.DH, computeUiScale() * userScale);
            try {
                gui.render(renderer, 0f, -10000f, -10000f);
            } finally {
                renderer.end();
                renderer.setTarget(0);
            }
            shatter.start(mxPx, myPx);
            gui.hideNow();
        } catch (Throwable t) {
            LOGGER.debug("Click Gui shatter failed", t);
            renderer.setTarget(0);
        }
    }

    private static void drawBackdropBlur(int fbW, int fbH) {
        try {
            ClickGui module = Client.get().moduleManager().get(ClickGui.class);
            if (module == null || module.blur == null || !module.blur.getValue()) {
                return;
            }
            float anim = gui.backdropAlpha();
            if (anim <= 0.002f) {
                return;
            }
            if (!ScreenBlur.isReady() || !ScreenBlur.capturedWithin(9L)) {
                ScreenBlur.captureForced(2);
            }
            if (!ScreenBlur.isReady()) {
                return;
            }
            float dark = module.blurDark == null ? 0.32f : module.blurDark.getValue();
            int alpha = Math.max(0, Math.min(255, Math.round(dark * 255f)));
            int tint = alpha << 24;
            Draw.blur(0f, 0f, fbW / 2f, fbH / 2f, Math.min(1f, anim), 0f, tint);
        } catch (Throwable t) {
            LOGGER.debug("Click Gui blur failed", t);
        }
    }

    private static float computeUiScale() {
        return 1f;
    }

    private static void ensureInit() throws IOException {
        if (renderer == null) {
            renderer = new Renderer2D();
        }
        if (gui == null) {
            gui = new AppleClickGui(ModelBuilder.build());
        }

    }

    private static void applyModuleScale() {
        try {
            ClickGui module = Client.get().moduleManager().get(ClickGui.class);
            if (module != null && module.size != null) {
                setUiScale(module.size.getValue());
            }
        } catch (Throwable ignored) {
        }
    }

    public static void open() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.currentScreen != null) {
            return;
        }
        try {
            applyModuleScale();
            ensureInit();
        } catch (Throwable t) {
            failed = true;
            LOGGER.error("Apple GUI failed to initialise", t);
            return;
        }
        gui.open();
        wantOpen = false;
        mc.setScreen(new AppleScreen());
    }

    public static void close() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc != null && AppleScreen.active != null) {
            mc.setScreen(null);
        }
    }

    public static void toggle() {
        if (AppleScreen.active != null) {
            close();
        } else {
            open();
        }
    }

    public static void onScreenClosed() {
        if (gui != null) {
            gui.close();
        }
    }

    public static boolean onKey(int key, int scancode, int action) {
        return gui != null && gui.onKey(key, scancode, action);
    }

    public static void onMouseButton(long window, int button, int action) {
        if (gui == null || !gui.isOpen()) {
            return;
        }
        try (MemoryStack stack = MemoryStack.stackPush()) {
            IntBuffer fw = stack.mallocInt(1);
            IntBuffer fh = stack.mallocInt(1);
            IntBuffer ww = stack.mallocInt(1);
            IntBuffer wh = stack.mallocInt(1);
            DoubleBuffer cx = stack.mallocDouble(1);
            DoubleBuffer cy = stack.mallocDouble(1);
            GLFW.glfwGetFramebufferSize(window, fw, fh);
            GLFW.glfwGetWindowSize(window, ww, wh);
            GLFW.glfwGetCursorPos(window, cx, cy);
            if (ww.get(0) <= 0 || wh.get(0) <= 0) {
                return;
            }
            double mxPx = cx.get(0) * fw.get(0) / ww.get(0);
            double myPx = cy.get(0) * fh.get(0) / wh.get(0);
            gui.onMouseButton(button, action, mxPx, myPx);
        }
    }

    public static void onScroll(double dy) {
        if (gui != null) {
            gui.onScroll(dy);
        }
    }

    public static void onChar(int codepoint) {
        if (gui != null) {
            gui.onChar(codepoint);
        }
    }
}