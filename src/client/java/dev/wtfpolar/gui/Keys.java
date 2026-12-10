package dev.wtfpolar.gui;

import org.lwjgl.glfw.GLFW;

import java.util.Locale;

public final class Keys {

    public static final int WHEEL_UP = 8;

    public static final int WHEEL_DOWN = 9;

    public static final int MOUSE_LAST = WHEEL_DOWN;

    private Keys() {
    }

    public static String name(int key) {
        if (key < 0) {
            return "";
        }
        switch (key) {
            case 0:
                return "LMB";
            case 1:
                return "RMB";
            case 2:
                return "MMB";
            case 3:
            case 4:
            case 5:
            case 6:
            case 7:
                return "MB" + (key + 1);
            case WHEEL_UP:
                return "WHEEL_UP";
            case WHEEL_DOWN:
                return "WHEEL_DN";
            case GLFW.GLFW_KEY_SPACE:
                return "SPACE";
            case GLFW.GLFW_KEY_LEFT_ALT:
                return "LALT";
            case GLFW.GLFW_KEY_RIGHT_ALT:
                return "RALT";
            case GLFW.GLFW_KEY_LEFT_CONTROL:
                return "LCTRL";
            case GLFW.GLFW_KEY_RIGHT_CONTROL:
                return "RCTRL";
            case GLFW.GLFW_KEY_LEFT_SHIFT:
                return "LSHIFT";
            case GLFW.GLFW_KEY_RIGHT_SHIFT:
                return "RSHIFT";
            case GLFW.GLFW_KEY_TAB:
                return "TAB";
            case GLFW.GLFW_KEY_ENTER:
                return "ENTER";
            case GLFW.GLFW_KEY_ESCAPE:
                return "ESC";
            default:
                break;
        }
        String name = GLFW.glfwGetKeyName(key, 0);
        if (name != null && !name.isEmpty()) {
            return name.toUpperCase(Locale.ROOT);
        }
        return "KEY" + key;
    }
}