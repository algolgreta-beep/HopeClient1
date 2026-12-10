package dev.wtfpolar.menu.gfx;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.slf4j.LoggerFactory;

public final class MenuLiquidGlass {
    private static GLProgram shader;
    private static int texture, width, height;
    private static int left, top;
    private static boolean captured, failed;

    private MenuLiquidGlass() { }

    public static void capture() {
        captured = false;
        if (failed) return;
        int previousRead = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
        int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
        try {
            if (shader == null) {
                try (InputStream in = MenuLiquidGlass.class.getResourceAsStream("/assets/client/shaders/menu/liquid_glass.fsh")) {
                    if (in == null) throw new IllegalStateException("Missing glass shader");
                    shader = new GLProgram("menu-liquid-glass", MenuGL.VERTEX, new String(in.readAllBytes(), StandardCharsets.UTF_8));
                }
            }
            left = Math.max(0, (int)Math.floor(MenuGL.sx(112)));
            top = Math.max(0, (int)Math.floor(MenuGL.sy(416)));
            int w = Math.min(MenuGL.viewWidth() - left, (int)Math.ceil(MenuGL.px(568)));
            int h = Math.min(MenuGL.viewHeight() - top, (int)Math.ceil(MenuGL.px(316)));
            if (w <= 0 || h <= 0) return;
            if (texture == 0) texture = GL11.glGenTextures();
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
            if (w != width || h != height) {
                width = w; height = h;
                GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, w, h, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer)null);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, 33071);
                GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, 33071);
            }
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING));
            GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, left, MenuGL.viewHeight() - top - h, w, h);
            captured = true;
        } catch (Exception error) {
            failed = true;
            LoggerFactory.getLogger("AppleMenu").error("Liquid glass unavailable; using standard buttons", error);
        } finally {
            GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, previousRead);
            GL11.glBindTexture(GL11.GL_TEXTURE_2D, previousTexture);
        }
    }

    public static boolean draw(float x, float y, float w, float h, float radius, float hover, float mouseX, float mouseY, boolean primary) {
        if (!captured || failed) return false;
        MenuGL.applyCommon(shader);
        shader.set1i("uBackdrop", 0);
        shader.set4("uCapture", left, top, width, height);
        shader.set4("uRect", MenuGL.sx(x), MenuGL.sy(y), MenuGL.px(w), MenuGL.px(h));
        shader.set2("uPointer", MenuGL.sx(mouseX), MenuGL.sy(mouseY));
        shader.set1("uScale", MenuGL.scale);
        shader.set1("uRadius", MenuGL.px(radius));
        shader.set1("uHover", hover);
        shader.set1("uPrimary", primary ? 1 : 0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, texture);
        MenuGL.quad(MenuGL.sx(x), MenuGL.sy(y), MenuGL.sx(x+w), MenuGL.sy(y+h), 0, 0, 1, 1);
        return true;
    }
}
