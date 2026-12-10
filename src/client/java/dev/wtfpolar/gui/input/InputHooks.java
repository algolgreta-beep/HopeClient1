package dev.wtfpolar.gui.input;

import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWCharCallback;
import org.lwjgl.glfw.GLFWMouseButtonCallback;
import org.lwjgl.glfw.GLFWScrollCallback;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import dev.wtfpolar.gui.AppleRuntime;

public final class InputHooks {
    private static final Logger LOGGER = LoggerFactory.getLogger("Apple/GUI");

    private static GLFWMouseButtonCallback prevMouse;
    private static GLFWScrollCallback prevScroll;
    private static GLFWCharCallback prevChar;

    private InputHooks() {
    }

    public static void install(long window) {
        prevMouse = GLFW.glfwSetMouseButtonCallback(window, new GLFWMouseButtonCallback() {
            @Override
            public void invoke(long w, int button, int action, int mods) {
                try {
                    AppleRuntime.onMouseButton(w, button, action);
                } catch (Throwable t) {
                    LOGGER.error("Apple GUI mouse handler failed", t);
                }
                if (prevMouse != null) {
                    prevMouse.invoke(w, button, action, mods);
                }
            }
        });

        prevScroll = GLFW.glfwSetScrollCallback(window, new GLFWScrollCallback() {
            @Override
            public void invoke(long w, double xoffset, double yoffset) {
                try {
                    AppleRuntime.onScroll(yoffset);
                } catch (Throwable t) {
                    LOGGER.error("Apple GUI scroll handler failed", t);
                }
                if (prevScroll != null) {
                    prevScroll.invoke(w, xoffset, yoffset);
                }
            }
        });

        prevChar = GLFW.glfwSetCharCallback(window, new GLFWCharCallback() {
            @Override
            public void invoke(long w, int codepoint) {
                try {
                    AppleRuntime.onChar(codepoint);
                } catch (Throwable t) {
                    LOGGER.error("Apple GUI char handler failed", t);
                }
                if (prevChar != null) {
                    prevChar.invoke(w, codepoint);
                }
            }
        });

        LOGGER.info("Apple GUI input hooks installed");
    }
}