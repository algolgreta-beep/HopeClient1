package dev.wtfpolar.gui;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;
import org.lwjgl.glfw.GLFW;

public final class AppleScreen extends Screen {
    public static AppleScreen active;

    public AppleScreen() {
        super(Text.literal("Apple"));
        active = this;
    }

    @Override
    public boolean shouldPause() {
        return false;
    }

    @Override
    public boolean keyPressed(KeyInput input) {
        int keyCode = input.key();
        if (AppleRuntime.onKey(keyCode, input.scancode(), GLFW.GLFW_PRESS)) {
            return true;
        }
        if (keyCode == GLFW.GLFW_KEY_RIGHT_SHIFT) {
            AppleRuntime.close();
            return true;
        }
        return super.keyPressed(input);
    }

    @Override
    public void removed() {
        if (active == this) {
            active = null;
        }
        AppleRuntime.onScreenClosed();
    }
}