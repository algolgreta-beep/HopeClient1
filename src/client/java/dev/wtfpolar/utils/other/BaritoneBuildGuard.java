package dev.wtfpolar.utils.other;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;

public final class BaritoneBuildGuard {

    private static final String MOD_ID = "baritone";
    private static Boolean humanized;

    private BaritoneBuildGuard() {
    }

    public static void log() {
        String version = "нет мода";
        String origin = "?";
        try {
            ModContainer mod = FabricLoader.getInstance().getModContainer(MOD_ID).orElse(null);
            if (mod != null) {
                version = mod.getMetadata().getVersion().getFriendlyString();
                origin = mod.getOrigin().getPaths().toString();
            }
        } catch (Throwable ignored) {
        }

        boolean ok = isHumanized();
        System.out.println("[Apple] Baritone: версия=" + version
                + ", гуманизация=" + (ok ? "ДА" : "НЕТ")
                + ", источник=" + origin);
        if (!ok) {
            System.out.println("[Apple] !!! ВНИМАНИЕ: загружен Baritone БЕЗ гуманизации (старый билд)."
                    + " Удали .gradle\\loom-cache\\remapped_mods\\remapped\\baritone и build\\loom-cache\\remapped_working,"
                    + " затем пересобери проект !!!");
        }
    }

    public static boolean isHumanized() {
        if (humanized == null) {
            boolean ok = false;
            try {
                Class.forName("baritone.utils.BlockPlaceHelper").getDeclaredField("reactionTicks");
                Class.forName("baritone.api.utils.MultipointAimHelper");
                ok = true;
            } catch (Throwable ignored) {
            }
            humanized = ok;
        }
        return humanized;
    }
}
