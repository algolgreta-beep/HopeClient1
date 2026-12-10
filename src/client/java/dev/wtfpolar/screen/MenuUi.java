package dev.wtfpolar.screen;

import net.minecraft.util.Identifier;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.font.Font;

public final class MenuUi {

    public static final float WIDTH = 960.0F;
    public static final float HEIGHT = 540.0F;

    private static float screenWidth = WIDTH;
    private static float screenHeight = HEIGHT;
    private static float scale = 1.0F;
    private static float originX = 0.0F;
    private static float originY = 0.0F;
    private static float shiftX = 0.0F;
    private static float shiftY = 0.0F;

    private MenuUi() {}

    public static void frame(float width, float height) {
        screenWidth = Math.max(1.0F, width);
        screenHeight = Math.max(1.0F, height);
        scale = Math.min(screenWidth / WIDTH, screenHeight / HEIGHT);
        if (scale <= 0.0001F) scale = 1.0F;
        originX = (screenWidth - WIDTH * scale) * 0.5F;
        originY = (screenHeight - HEIGHT * scale) * 0.5F;
        shiftX = 0.0F;
        shiftY = 0.0F;
    }

    public static float sw() {
        return screenWidth;
    }

    public static float sh() {
        return screenHeight;
    }

    public static float scale() {
        return scale;
    }

    public static float x(float value) {
        return originX + (value + shiftX) * scale;
    }

    public static float y(float value) {
        return originY + (value + shiftY) * scale;
    }

    public static float z(float value) {
        return value * scale;
    }

    public static float mx(double raw) {
        return (float) ((raw - originX) / scale) - shiftX;
    }

    public static float my(double raw) {
        return (float) ((raw - originY) / scale) - shiftY;
    }

    public static void shift(float x, float y) {
        shiftX += x;
        shiftY += y;
    }

    public static boolean inside(float px, float py, float x, float y, float width, float height) {
        return px >= x && px <= x + width && py >= y && py <= y + height;
    }

    public static void rect(float x, float y, float width, float height, int color, float radius) {
        RenderUtil.Render2D.rect(x(x), y(y), z(width), z(height), color, z(radius));
    }

    public static void gradient(float x, float y, float width, float height, int[] colors, float radius) {
        RenderUtil.Render2D.gradientRect(x(x), y(y), z(width), z(height), colors, z(radius));
    }

    public static void outline(float x, float y, float width, float height, float thickness, int color, float radius) {
        RenderUtil.Render2D.outline(x(x), y(y), z(width), z(height), Math.max(0.5F, z(thickness)), color, z(radius));
    }

    public static void texture(Identifier id, float x, float y, float width, float height, int color) {
        RenderUtil.Images.texture(id, x(x), y(y), z(width), z(height), color);
    }

    public static void icon(Identifier id, float x, float y, float width, float height, int color) {
        RenderUtil.Images.texture(id, x(x), y(y), z(width), z(height), 1.0F, color);
    }

    public static void head(String url, float x, float y, float size, float radius, int color) {
        RenderUtil.Images.url(url, x(x), y(y), z(size), z(size), 1.0F, z(radius), color);
    }

    public static void text(Font font, String text, float x, float y, float size, int color) {
        if (text == null || text.isEmpty()) return;
        font.draw(text, x(x), y(y), z(size), color);
    }

    public static void textCentered(Font font, String text, float centerX, float y, float size, int color) {
        if (text == null || text.isEmpty()) return;
        font.draw(text, x(centerX) - font.getWidth(text, z(size)) * 0.5F, y(y), z(size), color);
    }

    public static void textRight(Font font, String text, float rightX, float y, float size, int color) {
        if (text == null || text.isEmpty()) return;
        font.draw(text, x(rightX) - font.getWidth(text, z(size)), y(y), z(size), color);
    }

    public static void textVC(Font font, String text, float x, float top, float height, float size, int color) {
        if (text == null || text.isEmpty()) return;
        float offset = (height - font.getHeight(size)) * 0.5F;
        font.draw(text, x(x), y(top + offset), z(size), color);
    }

    public static float width(Font font, String text, float size) {
        return text == null || text.isEmpty() ? 0.0F : font.getWidth(text, size);
    }

    public static int alpha(int color, float mul) {
        float clamped = Math.max(0.0F, Math.min(1.0F, mul));
        int a = Math.round(((color >> 24) & 0xFF) * clamped);
        return (color & 0xFFFFFF) | (a << 24);
    }

    public static int mix(int from, int to, float t) {
        return ColorUtil.interpolateColor(from, to, Math.max(0.0F, Math.min(1.0F, t)));
    }
}
