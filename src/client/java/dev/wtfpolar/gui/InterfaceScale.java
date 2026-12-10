package dev.wtfpolar.gui;

import java.util.prefs.Preferences;

public final class InterfaceScale {
    private static final Preferences SETTINGS = Preferences.userRoot().node("AppleDlc/interface");
    private static int gui = clamp(SETTINGS.getInt("gui", 100));
    private static int hud = clamp(SETTINGS.getInt("hud", 100));

    private InterfaceScale() {}

    public static int gui() { return gui; }
    public static int hud() { return hud; }

    public static void setGui(int percent) {
        gui = clamp(percent);
        SETTINGS.putInt("gui", gui);
    }

    public static void setHud(int percent) {
        hud = clamp(percent);
        SETTINGS.putInt("hud", hud);
    }

    private static int clamp(int percent) {
        return Math.max(100, Math.min(150, percent));
    }
}
