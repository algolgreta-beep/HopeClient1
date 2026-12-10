package dev.wtfpolar.module.impl.display.hud;

import dev.redstones.mediaplayerinfo.IMediaSession;
import dev.redstones.mediaplayerinfo.MediaInfo;
import dev.redstones.mediaplayerinfo.MediaPlayerInfo;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.ui.hud.HudRenderContext;
import dev.wtfpolar.overlay.util.Animation;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.utils.render.MediaTextureUtil;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gl.RenderPipelines;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;

import java.util.Comparator;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

final class Extras {
    private Extras() {
    }


    private static final Parts.TabCard inventoryCard = new Parts.TabCard("nh.inventory");
    private static final float SLOT = 11.0F;
    private static final float SLOT_GAP = 1.0F;

    static void inventory(MinecraftClient mc, float x, float y) {
        if (mc.player == null) return;
        float bodyW = HudKit.BODY_PAD * 2.0F + 9 * SLOT + 8 * SLOT_GAP;
        float bodyH = HudKit.BODY_PAD * 2.0F + 3 * SLOT + 2 * SLOT_GAP;
        if (!inventoryCard.begin(true, bodyW, bodyH, x, y, false)) return;
        float a = inventoryCard.a;
        inventoryCard.drawTab(HudKit.icon("package"), "Inventory");
        inventoryCard.drawBody();
        float gx = inventoryCard.x + HudKit.BODY_PAD;
        float gy = inventoryCard.bodyY() + HudKit.BODY_PAD;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) {
                float sx = gx + col * (SLOT + SLOT_GAP);
                float sy = gy + row * (SLOT + SLOT_GAP);
                HudKit.rect(sx, sy, SLOT, SLOT, HudKit.R_SMALL, HudKit.with(0xFFFFFFFF, 0.05F * a));
                ItemStack stack = mc.player.getInventory().getStack(9 + row * 9 + col);
                if (stack.isEmpty()) continue;
                HudKit.item(stack, sx + 1.5F, sy + 1.5F, 8.0F, a);
                if (stack.getCount() > 1) {
                    String count = String.valueOf(stack.getCount());
                    float size = 4.0F;
                    float cw = dev.wtfpolar.overlay.render.FontText.textWidth(FontFace.SEMI_BOLD, count, size);
                    dev.wtfpolar.overlay.render.FontText.drawText(FontFace.SEMI_BOLD, count, sx + SLOT - cw - 0.5F, sy + SLOT - size - 0.3F,
                            size, HudKit.with(HudKit.TEXT, a));
                }
            }
        }
    }


    private static final String MUSIC = "nh.music";
    private static final float MW = 150.0F;
    private static final float COVER = 24.0F;
    private static final float MH = HudKit.BODY_PAD * 2.0F + COVER;
    private static final float BTN = 6.0F;
    private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "apple-hud-music");
        thread.setDaemon(true);
        return thread;
    });
    private static final Animation appear = new Animation();

    private static volatile IMediaSession session;
    private static volatile String title = "";
    private static volatile String artist = "";
    private static volatile long position;
    private static volatile long duration = 1;
    private static volatile boolean playing;
    private static volatile long lastSeen;
    private static long lastPoll;
    private static float progress;
    private static float prevX, playX, nextX, btnY;
    private static boolean drawn;

    private static void poll() {
        long now = System.currentTimeMillis();
        if (now - lastPoll < 250L) return;
        lastPoll = now;
        EXECUTOR.execute(() -> {
            try {
                IMediaSession current = MediaPlayerInfo.Instance.getMediaSessions().stream()
                        .max(Comparator.comparingInt(s -> s.getMedia().getPlaying() ? 1 : 0))
                        .orElse(null);
                session = current;
                if (current == null) return;
                MediaInfo info = current.getMedia();
                if (info.getTitle().isEmpty() && info.getArtist().isEmpty()) return;
                boolean changed = !info.getTitle().equals(title);
                title = info.getTitle();
                artist = info.getArtist();
                duration = Math.max(1, info.getDuration());
                position = Math.max(0, Math.min(info.getPosition(), duration));
                playing = info.getPlaying();
                lastSeen = System.currentTimeMillis();
                if (changed || !MediaTextureUtil.hasArtwork()) MediaTextureUtil.updateArtwork(info.getArtworkPng());
            } catch (Throwable ignored) {
            }
        });
    }

    static void music(float defX, float defY) {
        poll();
        boolean hasMedia = System.currentTimeMillis() - lastSeen < 2000L;
        appear.update();
        appear.animateTo(hasMedia || HudRenderContext.isVisible() ? 1.0 : 0.0, 0.3, Easings.EASE_OUT_QUART);
        float a = appear.floatValue();
        drawn = a > 0.003F;
        if (!drawn) return;
        float[] pos = HudManager.getPosition(MUSIC, defX, defY);
        float x = pos[0];
        float y = pos[1];
        HudManager.register(MUSIC, x, y, MW, MH);
        y += (1.0F - a) * 3.0F;
        HudKit.panel(x, y, MW, MH, HudKit.CHIP, a);

        float cx = x + HudKit.BODY_PAD;
        float cy = y + HudKit.BODY_PAD;
        DrawContext context = HudRenderContext.getDrawContext2();
        if (hasMedia && MediaTextureUtil.hasArtwork() && context != null) {
            Render2D.bumpLayer(context);
            context.createNewRootLayer();
            float k = GuiScale.normalizeScale();
            int size = Math.max(1, Math.round(COVER * k));
            context.drawTexture(RenderPipelines.GUI_TEXTURED, MediaTextureUtil.ARTWORK_ID,
                    Math.round(cx * k), Math.round(cy * k), 0.0F, 0.0F, size, size, size, size, HudKit.with(0xFFFFFFFF, a));
        } else {
            HudKit.rect(cx, cy, COVER, COVER, 4.0F, HudKit.with(0xFFFFFFFF, 0.06F * a));
            HudKit.image(HudKit.icon("music"), cx + 8.0F, cy + 8.0F, 8.0F, HudKit.with(HudKit.ICON, a));
        }

        float tx = cx + COVER + 6.0F;
        float right = x + MW - HudKit.BODY_PAD;
        float controlsW = BTN * 3 + 5.0F * 2;
        btnY = cy + 1.0F;
        prevX = right - controlsW;
        playX = prevX + BTN + 5.0F;
        nextX = playX + BTN + 5.0F;
        HudKit.image(HudKit.icon("prev"), prevX, btnY, BTN, HudKit.with(HudKit.META, a));
        HudKit.image(HudKit.icon(playing && hasMedia ? "pause" : "play"), playX, btnY, BTN, HudKit.with(HudKit.ICON, a));
        HudKit.image(HudKit.icon("next"), nextX, btnY, BTN, HudKit.with(HudKit.META, a));

        String shownTitle = hasMedia ? title : "Nothing playing";
        String shownArtist = hasMedia ? artist : "-";
        HudKit.text(FontFace.SEMI_BOLD, HudKit.fit(FontFace.SEMI_BOLD, shownTitle, prevX - tx - 4.0F), tx, cy + 4.0F, HudKit.with(HudKit.TEXT, a));
        String time = hasMedia ? clock(position) + " / " + clock(duration) : "0:00 / 0:00";
        float timeW = HudKit.width(FontFace.SEMI, time);
        HudKit.text(FontFace.SEMI, HudKit.fit(FontFace.SEMI, shownArtist, right - tx - timeW - 6.0F), tx, cy + 13.0F, HudKit.with(HudKit.META, a));
        HudKit.text(FontFace.SEMI, time, right - timeW, cy + 13.0F, HudKit.with(HudKit.META, a));

        float barW = right - tx;
        float target = hasMedia ? barW * (position / (float) duration) : 0.0F;
        progress += (Math.max(0.0F, Math.min(barW, target)) - progress) * 0.18F;
        float barY = cy + COVER - 2.0F;
        HudKit.rect(tx, barY, barW, 2.0F, 1.0F, HudKit.with(0xFFFFFFFF, 0.08F * a));
        HudKit.rect(tx, barY, progress, 2.0F, 1.0F, HudKit.with(HudKit.ICON, a));
    }

    static boolean musicClick(double mouseX, double mouseY, int button) {
        if (!drawn || button != 0) return false;
        IMediaSession active = session;
        if (active == null) return false;
        float[] m = HudManager.toHudCoords(mouseX, mouseY);
        if (inside(m, prevX)) {
            EXECUTOR.execute(active::previous);
            return true;
        }
        if (inside(m, playX)) {
            EXECUTOR.execute(active::playPause);
            return true;
        }
        if (inside(m, nextX)) {
            EXECUTOR.execute(active::next);
            return true;
        }
        return false;
    }

    private static boolean inside(float[] m, float bx) {
        return m[0] >= bx - 2.5F && m[0] <= bx + BTN + 2.5F && m[1] >= btnY - 2.5F && m[1] <= btnY + BTN + 2.5F;
    }

    private static String clock(long seconds) {
        return seconds / 60 + ":" + String.format("%02d", seconds % 60);
    }
}
