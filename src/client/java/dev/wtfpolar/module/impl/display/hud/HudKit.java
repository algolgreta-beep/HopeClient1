package dev.wtfpolar.module.impl.display.hud;

import dev.wtfpolar.overlay.render.CornerRadii;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.ui.UiTheme;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.entry.RegistryEntry;

final class HudKit {
    static final String ICONS = "assets/client/textures/hud2/";
    static final String GUI_ICONS = ICONS + "gui/";

    static final int BG = 0xFF0C0C0C;
    static final int TEXT = 0xFFF5F5F5;
    static final int META = 0xFF8F8F8F;
    static final int ICON = 0xFFDCD2FF;
    static final int GREEN = 0xFF86EFAC;
    static final int RED = 0xFFFCA5A5;
    static final int AMBER = 0xFFFCD34D;

    static final float CHIP_H = 16.0F;
    static final float R = 6.0F;
    static final float R_SMALL = 2.0F;
    static final float PAD_X = 6.0F;
    static final float ICON_SIZE = 6.0F;
    static final float SPRITE = 7.0F;
    static final float LEAD_GAP = 4.0F;
    static final float FONT = 6.0F;
    static final float GAP = 2.0F;
    static final float BODY_PAD = 6.0F;
    static final float ROW_H = 8.0F;
    static final float ROW_GAP = 4.0F;
    static final float MARGIN = 12.0F;

    static final CornerRadii CHIP = CornerRadii.uniform(R);
    static final CornerRadii TAB = CornerRadii.corners(R, R, R_SMALL, R_SMALL);
    static final CornerRadii BODY = CornerRadii.corners(R_SMALL, R, R, R);

    private HudKit() {
    }

    static int with(int color, float a) {
        return UiTheme.withAlpha(color, a);
    }

    static void panel(float x, float y, float w, float h, CornerRadii radii, float a) {
        if (a <= 0.003F || w <= 0.5F || h <= 0.5F) return;
        float strength = Hud.strength();
        if (Hud.glass()) {
            glass(x, y, w, h, radii, a, strength);
            return;
        }
        float blur = clamp01(strength / 2.0F) * 1.4F;
        ShapeDrawing.drawBlurShape(ShapeDrawing.ShapeDrawingEntry.LOW, true, x, y, w, h, Math.min(1.0F, a * Math.max(0.05F, blur)),
                radii, BG, Hud.density(), 0);
    }

    private static void glass(float x, float y, float w, float h, CornerRadii radii, float a, float strength) {
        var ctx = dev.wtfpolar.overlay.ui.hud.HudRenderContext.getDrawContext2();
        org.joml.Matrix3x2f m = ctx == null ? new org.joml.Matrix3x2f()
                : new org.joml.Matrix3x2f(GuiScale.guiMatrix(ctx));
        org.joml.Vector2f p0 = m.transformPosition(new org.joml.Vector2f(x, y));
        org.joml.Vector2f p1 = m.transformPosition(new org.joml.Vector2f(x + w, y + h));
        float k = (p1.x - p0.x) / Math.max(0.001F, w);
        float gx = p0.x, gy = p0.y, gw = p1.x - p0.x, gh = p1.y - p0.y;
        float rb = R * k, rs = R_SMALL * k;
        float[] r = radii == TAB ? new float[]{rb, rb, rs, rs}
                : radii == BODY ? new float[]{rs, rb, rb, rb} : new float[]{rb, rb, rb, rb};
        int tint = with(BG, Hud.density() * a);
        if (ctx != null) ctx.createNewRootLayer();
        if (dev.wtfpolar.utils.render.ScreenBlur.isBlurAllowed()) {
            dev.wtfpolar.utils.render.Draw.glass(gx, gy, gw, gh, a, r, tint, strength);
        } else {
            dev.wtfpolar.utils.render.Draw.rect(gx, gy, gw, gh, tint, r[0], r[1], r[2], r[3]);
        }
        dev.wtfpolar.utils.render.Draw.glassOutline(gx, gy, gw, gh, 0.55F * k, r[0], r[1], r[2], r[3], Math.min(1.0F, a), 0.85F);
        if (ctx != null) ctx.createNewRootLayer();
    }

    static void rect(float x, float y, float w, float h, float r, int color) {
        if (w <= 0.0F || h <= 0.0F || (color >>> 24) == 0) return;
        Render2D.drawRect2(x, y, w, h, r, color);
    }


    static float width(FontFace face, String s) {
        return s == null || s.isEmpty() ? 0.0F : FontText.textWidth(face, s, FONT);
    }

    static void text(FontFace face, String s, float x, float cy, int color) {
        if (s == null || s.isEmpty() || (color >>> 24) == 0) return;
        FontText.drawText(face, s, snap(x), snap(cy - FONT * 0.6F), FONT, color);
    }

    static String fit(FontFace face, String s, float maxW) {
        if (s == null) return "";
        if (width(face, s) <= maxW) return s;
        int end = s.length();
        while (end > 0 && width(face, s.substring(0, end) + "...") > maxW) end--;
        return s.substring(0, end) + "...";
    }


    static void image(String path, float x, float y, float size, int color) {
        if (path == null || (color >>> 24) == 0) return;
        if (path.startsWith("svg:")) {
            int bar = path.indexOf('|');
            String name = path.substring(4, bar);
            String tex = SvgIcons.texture(name, size * GuiScale.baseScale() * 1.25F);
            path = tex != null ? tex : path.substring(bar + 1);
        }
        Render2D.drawImage8(path, snap(x), snap(y), size, size, 0.0F, color);
    }

    static String icon(String name) {
        return "svg:" + name + "|" + ICONS + name + ".png";
    }

    static String guiIcon(String name) {
        String n = name == null || name.isEmpty() ? "gear" : name;
        return "svg:" + n + "|" + GUI_ICONS + n + ".png";
    }

    static void item(ItemStack stack, float x, float y, float size, float a) {
        if (stack == null || stack.isEmpty() || a <= 0.01F) return;
        ItemRenderCache.drawItem(stack, snap(x), snap(y), size, ItemDrawOptions.noDecorations(a));
    }

    static void effect(RegistryEntry<StatusEffect> effect, float x, float y, float size, float a) {
        if (effect == null || a <= 0.01F) return;
        Render2D.pushAlpha(a);
        Render2D.drawEffectIconWhite(effect, x, y, size);
        Render2D.popAlpha();
    }

    static void head(String skin, float x, float y, float size, float r, int color) {
        if (skin == null || (color >>> 24) == 0) return;
        Render2D.drawImage4(skin, x, y, size, size, r, 0.25F, 0.125F, 0.125F, 0.25F, 0.25F, color);
        Render2D.drawImage4(skin, x, y, size, size, r, 0.25F, 0.625F, 0.125F, 0.75F, 0.25F, color);
    }

    static float snap(float v) {
        return Math.round(v * 2.0F) / 2.0F;
    }

    static float clamp01(float v) {
        return v < 0.0F ? 0.0F : (v > 1.0F ? 1.0F : v);
    }

    static String roman(int level) {
        return switch (level) {
            case 1 -> "";
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            case 6 -> "VI";
            case 7 -> "VII";
            case 8 -> "VIII";
            case 9 -> "IX";
            case 10 -> "X";
            default -> String.valueOf(level);
        };
    }

    static String clock(int seconds) {
        seconds = Math.max(0, seconds);
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }
}
