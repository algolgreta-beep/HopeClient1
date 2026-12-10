package dev.wtfpolar.module.impl.display.interfaceimpl;

import net.minecraft.util.Identifier;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.font.Fonts;

final class DeluxePanelRenderer {
    private static int accent() { return ColorUtil.client(); }
    private static int text() { return ColorUtil.getColor(244, 245, 248); }
    static final float HEADER_HEIGHT = 13F;
    static final float ROW_HEIGHT = 11F;
    static final float ROW_GAP = 2F;

    private DeluxePanelRenderer() {}

    static float textWidth(String value, float scale) {
        return Fonts.sadnesBold.getWidth(value, 6F * scale);
    }

    static float headerWidth(String title, float scale) {
        return (20F * scale) + textWidth(title, scale);
    }

    static float chipWidth(String value, float scale, float iconWidth) {
        return (8F + iconWidth + (iconWidth > 0 ? 4F : 0F)) * scale + textWidth(value, scale);
    }

    static void panel(float x, float y, float width, float height, float scale, boolean blur) {
        float radius = 4.5F * scale;
        int tint = ColorUtil.replAlpha(ColorUtil.background(), 184F / 255F);
        if (blur) RenderUtil.Blur.blur(x, y, width, height, 0.65F, radius, tint);
        RenderUtil.Render2D.rect(x, y, width, height, tint, radius);
    }

    static void header(float x, float y, float width, String title, String icon, float scale, boolean blur) {
        panel(x, y, width, HEADER_HEIGHT * scale, scale, blur);
        icon(icon, x + 4F * scale, y + 2.5F * scale, 8F * scale);
        Fonts.sadnesBold.draw(title, x + 16F * scale, y + 3F * scale, 6F * scale, text());
    }

    static void chip(float x, float y, float width, String label, String icon, float scale, boolean blur) {
        panel(x, y, width, ROW_HEIGHT * scale, scale, blur);
        float tx = x + 4F * scale;
        if (icon != null) {
            icon(icon, x + 3F * scale, y + 1.5F * scale, 8F * scale);
            tx = x + 15F * scale;
        }
        Fonts.sadnesBold.draw(label, tx, y + 2.5F * scale, 6F * scale, text());
    }

    static void icon(String name, float x, float y, float size) {
        RenderUtil.Images.texture(Identifier.of("client", "textures/gui/deluxe/" + name + ".png"),
                x, y, size, size, accent());
    }
}
