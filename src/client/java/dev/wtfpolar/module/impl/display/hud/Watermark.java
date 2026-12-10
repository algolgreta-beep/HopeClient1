package dev.wtfpolar.module.impl.display.hud;

import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.util.Animation;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.utils.math.ServerUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;

final class Watermark {
    private static final String ID = "nh.watermark";
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm");

    private static final Parts.ChipSet top = new Parts.ChipSet();
    private static final Parts.ChipSet bottom = new Parts.ChipSet();
    private static final Animation fps = new Animation();
    private static final Animation bps = new Animation();
    private static final Animation appear = new Animation();

    private Watermark() {
    }

    static void render(MinecraftClient mc, Hud hud, float defX, float defY) {
        fps.update();
        fps.animateTo(mc.getCurrentFps(), 0.25, Easings.EASE_OUT_QUART);
        double speed = 0.0;
        if (mc.player != null) {
            var v = mc.player.getVelocity();
            speed = Math.sqrt(v.x * v.x + v.z * v.z) * 20.0;
        }
        bps.update();
        bps.animateTo(speed, 0.3, Easings.EASE_OUT_QUART);

        top.begin();
        bottom.begin();
        int order = 0;

        Parts.Chip brand = top.chip("brand");
        brand.clearLead();
        brand.icon = HudKit.icon("logo");
        brand.value = "Apple";
        brand.unit = null;
        brand.sort = order++;

        if (hud.watermark.getValue("FPS")) {
            int value = Math.round(fps.floatValue());
            chip(top, "fps", HudKit.guiIcon("gauge-high"), String.valueOf(value), "fps", order++);
        }
        if (hud.watermark.getValue("Пинг")) {
            int ping = 0;
            if (mc.player != null && mc.getNetworkHandler() != null) {
                PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
                if (entry != null) ping = entry.getLatency();
            }
            chip(top, "ping", HudKit.guiIcon("signal"), String.valueOf(ping), "ms", order++);
        }
        if (hud.watermark.getValue("BPS")) {
            chip(top, "bps", HudKit.guiIcon("person-running"), String.format(Locale.ROOT, "%.1f", bps.floatValue()), "bps", order++);
        }
        if (hud.watermark.getValue("TPS")) {
            chip(top, "tps", HudKit.icon("pulse"), String.format(Locale.ROOT, "%.1f", ServerUtil.TPS), "tps", order++);
        }

        order = 0;
        if (hud.watermark.getValue("Время")) {
            chip(bottom, "time", HudKit.guiIcon("clock"), LocalTime.now().format(CLOCK), null, order++);
        }
        if (hud.watermark.getValue("Координаты") && mc.player != null) {
            chip(bottom, "coords", HudKit.guiIcon("location-dot"),
                    mc.player.getBlockX() + "  " + mc.player.getBlockY() + "  " + mc.player.getBlockZ(), null, order++);
        }
        if (hud.watermark.getValue("Ник")) {
            String nick = mc.getSession() == null ? "Player" : mc.getSession().getUsername();
            chip(bottom, "nick", HudKit.guiIcon("user"), nick, null, order++);
        }

        List<Parts.Chip> row1 = top.live(java.util.Comparator.comparingDouble(c -> c.sort));
        List<Parts.Chip> row2 = bottom.live(java.util.Comparator.comparingDouble(c -> c.sort));
        float w1 = Parts.ChipSet.rowWidth(row1);
        float w2 = Parts.ChipSet.rowWidth(row2);
        float row2Vis = bottom.anyVisible() ? 1.0F : 0.0F;
        float h = HudKit.CHIP_H + (HudKit.CHIP_H + HudKit.GAP) * row2Vis;

        appear.update();
        appear.animateTo(1.0, 0.35, Easings.EASE_OUT_QUART);
        float a = appear.floatValue();
        float[] pos = HudManager.getPosition(ID, defX, defY);
        float x = pos[0];
        float y = pos[1];
        HudManager.register(ID, x, y, Math.max(w1, w2), h);
        Parts.ChipSet.drawRow(row1, x, y, a);
        Parts.ChipSet.drawRow(row2, x, y + HudKit.CHIP_H + HudKit.GAP, a);
    }

    private static void chip(Parts.ChipSet set, String key, String icon, String value, String unit, int sort) {
        Parts.Chip chip = set.chip(key);
        chip.clearLead();
        chip.icon = icon;
        chip.value = value;
        chip.unit = unit;
        chip.sort = sort;
    }
}
