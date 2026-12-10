package dev.wtfpolar.gui;

public final class Theme {
    private Theme() {
    }

    public static final int PANEL_BG = 0xE60C0C0C;
    public static final int PANEL_BORDER = 0x0FFFFFFF;

    public static final int CARD_BG = 0x08FFFFFF;
    public static final int CARD_BORDER = 0x0AFFFFFF;
    public static final int CARD_BORDER_HOT = 0x1FFFFFFF;
    public static final int HOVER_BG = 0x06FFFFFF;

    public static final int TEXT = 0xFFF5F5F5;
    public static final int DIM_TEXT = 0xFFD1D1D1;
    public static final int MUTED = 0xFF8F8F8F;
    public static final int LABEL = 0xFF6B6B6B;

    public static final int ACCENT = 0xFFDCD2FF;

    public static final int DIVIDER = 0x0AFFFFFF;
    public static final int TRACK = 0x1FFFFFFF;
    public static final int FILL = 0xFFDCD2FF;

    public static final int TOGGLE_OFF_TRACK = 0x1FFFFFFF;
    public static final int TOGGLE_OFF_KNOB = 0xFF6B6B6B;
    public static final int TOGGLE_ON_TRACK = 0xFFDCD2FF;
    public static final int TOGGLE_ON_KNOB = 0xFF0C0C0C;

    public static final int FIELD_BG = 0x0AFFFFFF;
    public static final int FIELD_HOT = 0x16FFFFFF;
    public static final int CTRL_TEXT = 0xFFE6E6E9;
    public static final int CTRL_BORDER = 0x0FFFFFFF;
    public static final int CTRL_BORDER_HOT = 0x24FFFFFF;

    public static final int SEARCH_BG = 0x08FFFFFF;
    public static final int SEARCH_BORDER = 0x0FFFFFFF;

    public static final int NAV_ACTIVE_BG = 0x0AFFFFFF;

    public static final int BADGE_BG = 0x0FFFFFFF;
    public static final int BADGE_TEXT = 0xFFA2A2A8;
    public static final int BIND_BG = 0x08FFFFFF;
    public static final int BIND_BORDER = 0x12FFFFFF;

    public static final int POPUP_BG = 0xFF141416;
    public static final int POPUP_HOVER = 0x14FFFFFF;

    public static final float UI_SCALE = 1.0f;

    public static int alpha(int color, float mul) {
        int a = Math.round(((color >>> 24) & 255) * mul);
        if (a < 0) a = 0;
        if (a > 255) a = 255;
        return (a << 24) | (color & 0x00FFFFFF);
    }

    public static int mix(int c0, int c1, float t) {
        if (t < 0f) t = 0f;
        if (t > 1f) t = 1f;
        int a = lerp8((c0 >>> 24) & 255, (c1 >>> 24) & 255, t);
        int r = lerp8((c0 >> 16) & 255, (c1 >> 16) & 255, t);
        int g = lerp8((c0 >> 8) & 255, (c1 >> 8) & 255, t);
        int b = lerp8(c0 & 255, c1 & 255, t);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    private static int lerp8(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }
}