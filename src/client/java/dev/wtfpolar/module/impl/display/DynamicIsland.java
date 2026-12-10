package dev.wtfpolar.module.impl.display;

import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector2f;
import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.event_impl.MousePressEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.media.island.CoverTexture;
import dev.wtfpolar.media.island.Lyrics;
import dev.wtfpolar.media.island.MediaSession;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.DragSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.RenderUtil;
import dev.wtfpolar.utils.render.Scissor;
import dev.wtfpolar.utils.render.font.Fonts;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

@ModuleInfo(
        name = "Dynamic Island",
        desc = "Плавающий островок с играющим треком, текстом песни и обложкой",
        category = Category.RENDER
)
public class DynamicIsland extends Module {

    private static final float PILL_HEIGHT = 24.0f;
    private static final float COVER_SIZE = 16.0f;
    private static final float TEXT_SIZE = 7.5f;
    private static final float MIN_WIDTH = 130.0f;
    private static final DateTimeFormatter TIME_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final BooleanSetting showLyrics = new BooleanSetting(this, "Текст песни", true);
    private final BooleanSetting showProgress = new BooleanSetting(this, "Полоса прогресса", true);
    private final BooleanSetting showEqualizer = new BooleanSetting(this, "Эквалайзер", true);
    private final BooleanSetting showStatus = new BooleanSetting(this, "Часы и сеть", true);
    private final ModeSetting timeFormat = new ModeSetting(this, "Формат времени", "Часы", "Часы", "Трек")
            .setVisible(() -> showStatus.getValue());
    private final BooleanSetting alwaysShow = new BooleanSetting(this, "Всегда показывать", true);
    private final SliderSetting maxWidth = new SliderSetting(this, "Макс. ширина", 260.0F, 150.0F, 380.0F, 10.0F);
    private final DragSetting position = new DragSetting(this, "Dynamic Island", new Vector2f(415, 4));

    private static final String[] IDLE_LABELS = {"Apple", "Apple .", "Apple ..", "Apple ..."};

    private float openT = 0.0f;
    private float widthSmooth = MIN_WIDTH;
    private float smoothProgress = 0.0f;
    private float beatAnim = 0.0f;
    private float lineTransition = 1.0f;
    private String lastLine = "";
    private long lastRenderNanos = 0L;

    private String cachedLyricKey = "";
    private float cachedLyricWidth = 0.0f;
    private float cachedIdleBrandWidth = -1.0f;
    private long cachedWallMinute = -1L;
    private String cachedWallTimeStr = "";
    private float cachedWallTimeW = 0.0f;
    private long cachedTrackSec = -1L;
    private String cachedTrackTimeStr = "00:00";
    private float cachedTrackTimeW = 0.0f;
    private String cachedRawTitle = "";
    private String cachedRawArtist = "";
    private String cachedTrackLabel = "...";

    private float islandX, islandY, islandW, islandH;
    private boolean mediaPresent;

    public DynamicIsland() {
        position.setVisible(() -> false);
    }

    @Override
    protected void onEnable() {
        openT = 0.0f;
        widthSmooth = MIN_WIDTH;
        lastRenderNanos = 0L;
        MediaSession.keepAlive();
    }

    @EventHandler
    public void onMousePress(MousePressEvent event) {
        if (!isEnabled() || event.getAction() != GLFW.GLFW_PRESS || event.getButton() != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            return;
        }
        if (mc.currentScreen != null && !(mc.currentScreen instanceof ChatScreen)) {
            return;
        }
        if (!mediaPresent || openT < 0.5f) {
            return;
        }
        float scale = (float) (mc.getWindow().getScaleFactor() / 2.0);
        float mx = (float) event.getMouseX() * scale;
        float my = (float) event.getMouseY() * scale;
        if (mx >= islandX && mx <= islandX + islandW && my >= islandY && my <= islandY + islandH) {
            MediaSession.togglePlayback();
        }
    }

    @EventHandler
    public void onDisplay(EventDisplay event) {
        if (!isEnabled()) return;

        MediaSession.keepAlive();

        long nowNanos = System.nanoTime();
        float dt = lastRenderNanos == 0L ? 0.016f : Math.min(0.05f, (nowNanos - lastRenderNanos) / 1.0e9f);
        lastRenderNanos = nowNanos;

        boolean present = MediaSession.present();
        boolean demoMode = !present && alwaysShow.getValue();
        boolean hasMedia = present || demoMode;
        mediaPresent = present;

        openT = approach(openT, 1.0f, 16.0f, dt);
        if (openT <= 0.02f) {
            position.size.set(0, 0);
            return;
        }

        long pos = demoMode ? (System.currentTimeMillis() % 180000L) : MediaSession.positionMs();
        long duration = demoMode ? 180000L : MediaSession.durationMs();

        String title = present ? MediaSession.title() : (demoMode ? "Starboy" : "");
        String artist = present ? MediaSession.artist() : (demoMode ? "The Weeknd" : "");
        if (present && !title.isEmpty()) {
            Lyrics.ensure(artist, title, duration);
        }

        float targetW;
        String lyricText = "";
        boolean hasLyrics = false;
        if (hasMedia) {
            lyricText = resolveText(pos, title, artist, demoMode);
            hasLyrics = showLyrics.getValue() && (Lyrics.has() || demoMode);
            float measuredText = measureCachedLyricWidth(lyricText);
            float eqW = showEqualizer.getValue() ? 15.0f : 0.0f;
            float overhead = 5.0f + COVER_SIZE + 6.0f + 6.0f + eqW + 6.0f;
            float desiredTextW = Math.max(38.0f, measuredText + 6.0f);
            targetW = MathHelper.clamp(overhead + desiredTextW, MIN_WIDTH, maxWidth.getValue());
        } else {
            if (cachedIdleBrandWidth < 0.0f) {
                cachedIdleBrandWidth = Fonts.sf_bold.getWidth("Apple", 8.5f);
            }
            targetW = 5.0f + COVER_SIZE + 6.5f + cachedIdleBrandWidth + 8.5f;
        }

        widthSmooth = approach(widthSmooth, targetW, 14.0f, dt);
        float w = widthSmooth;
        float h = PILL_HEIGHT;
        float radius = h * 0.5f;

        float x = position.position.x;
        float y = position.position.y;
        islandX = x;
        islandY = y;
        islandW = w;
        islandH = h;
        position.size.set(w, h);

        int accent = ColorUtil.getClientColor1(1);
        float centerY = y + h * 0.5f;
        float animT = openT;

        if (showStatus.getValue()) {
            drawStatusIndicators(x, w, centerY, pos, animT);
        }

        int bgColor = withAlpha(0xFF121317, 0.88f * animT);
        RenderUtil.Render2D.glow(x, y, w, h, withAlpha(0xFF000000, 0.30f * animT), radius, 12, 1);
        RenderUtil.Render2D.rect(x, y, w, h, bgColor, radius);
        RenderUtil.Render2D.outline(x, y, w, h, 0.75f, withAlpha(0xFFFFFFFF, 0.10f * animT), radius);

        float coverX = x + 4.5f;
        float coverY = centerY - COVER_SIZE * 0.5f;

        if (hasMedia) {
            drawCoverArt(coverX, coverY, COVER_SIZE, artist, title, accent, animT);

            float eqRight = x + w - 6.0f;
            if (showEqualizer.getValue()) {
                drawEqualizer(eqRight, centerY, demoMode, accent, dt, animT);
            }

            float textLeft = coverX + COVER_SIZE + 6.0f;
            float textRight = x + w - 6.0f - (showEqualizer.getValue() ? 18.0f : 0.0f);
            float textAreaW = Math.max(10.0f, textRight - textLeft);

            if (showProgress.getValue()) {
                drawLyricText(lyricText, textLeft, y + 8.5f, textAreaW, pos, hasLyrics, demoMode, dt, animT);
                drawProgressBar(textLeft, y + 17.5f, textAreaW, pos, duration, dt, animT);
            } else {
                drawLyricText(lyricText, textLeft, centerY - 1.0f, textAreaW, pos, hasLyrics, demoMode, dt, animT);
            }
        } else {
            drawIdleLogoBox(coverX, coverY, COVER_SIZE, accent, animT);
            float time = System.currentTimeMillis() / 1000.0f;
            int dotCount = ((int) (time * 2.2f)) & 3;
            Fonts.sf_bold.draw(IDLE_LABELS[dotCount], coverX + COVER_SIZE + 6.5f, centerY - 3.6f, 8.5f,
                    withAlpha(0xFFF5F5F7, animT));
        }
    }

    private void drawStatusIndicators(float x, float width, float centerY, long positionMs, float animT) {
        String timeStr;
        float timeW;
        if (timeFormat.is("Трек")) {
            long sec = Math.max(0L, positionMs / 1000L);
            if (sec != cachedTrackSec) {
                cachedTrackSec = sec;
                cachedTrackTimeStr = formatTrackTime(positionMs);
                cachedTrackTimeW = Fonts.sf_regular.getWidth(cachedTrackTimeStr, 7.5f);
            }
            timeStr = cachedTrackTimeStr;
            timeW = cachedTrackTimeW;
        } else {
            long minute = System.currentTimeMillis() / 60_000L;
            if (minute != cachedWallMinute) {
                cachedWallMinute = minute;
                cachedWallTimeStr = LocalTime.now().format(TIME_FORMATTER);
                cachedWallTimeW = Fonts.sf_regular.getWidth(cachedWallTimeStr, 7.5f);
            }
            timeStr = cachedWallTimeStr;
            timeW = cachedWallTimeW;
        }
        Fonts.sf_regular.draw(timeStr, x - 10.0f - timeW, centerY - 3.4f, 7.5f, withAlpha(0xFFF5F5F7, animT));

        float bx = x + width + 10.0f;
        int barColor = withAlpha(0xFFE6E8F2, animT);
        for (int i = 0; i < 3; i++) {
            float barH = 3.0f + i * 2.0f;
            RenderUtil.Render2D.rect(bx + i * 3.2f, centerY + 4.5f - barH, 2.0f, barH, barColor, 1.0f);
        }
    }

    private void drawIdleLogoBox(float x, float y, float size, int accent, float animT) {
        RenderUtil.Render2D.glow(x, y, size, size, withAlpha(accent, 0.22f * animT), 4.5f, 6, 1);
        RenderUtil.Render2D.rect(x, y, size, size, withAlpha(0xFF1C1C24, animT), 4.5f);
        Fonts.icon.drawCentered("M", x + size * 0.5f, y + size * 0.5f - 0.5f, 7.0f, withAlpha(0xFFFFFFFF, animT));
    }

    private void drawCoverArt(float x, float y, float size, String artist, String title, int accent, float animT) {
        try {
            Identifier coverId = CoverTexture.get(artist, title);
            if (coverId != null && CoverTexture.isRealArtwork()) {
                RenderUtil.Images.texture(coverId, x, y, size, size, 1.0f, 4.5f, withAlpha(0xFFFFFFFF, animT));
                RenderUtil.Render2D.outline(x, y, size, size, 0.65f, withAlpha(0xFFFFFFFF, 0.16f * animT), 4.5f);
                return;
            }

            int topCol = ColorUtil.interpolateColor(accent, 0xFFFF2D55, 0.60f);
            int botCol = ColorUtil.interpolateColor(accent, 0xFF5856D6, 0.60f);
            int[] gradient = {
                    withAlpha(topCol, animT), withAlpha(topCol, animT),
                    withAlpha(botCol, animT), withAlpha(botCol, animT)
            };
            RenderUtil.Render2D.gradientRect(x, y, size, size, gradient, 4.5f);
            RenderUtil.Render2D.outline(x, y, size, size, 0.65f, withAlpha(0xFFFFFFFF, 0.20f * animT), 4.5f);
            Fonts.icon.drawCentered("M", x + size * 0.5f, y + size * 0.5f - 0.5f, 7.0f, withAlpha(0xFFFFFFFF, animT));
        } catch (Throwable ignored) {
        }
    }

    private void drawEqualizer(float right, float centerY, boolean demoMode, int accent, float dt, float animT) {
        float barWidth = 1.8f;
        float gap = 1.5f;
        float maxHeight = 10.0f;
        float minHeight = 2.0f;
        float time = System.currentTimeMillis() / 1000.0f;
        boolean playing = demoMode || MediaSession.playing();

        beatAnim = MathHelper.clamp(beatAnim + (playing ? 1.0f : -1.0f) * dt * 4.0f, 0.0f, 1.0f);

        for (int i = 0; i < 4; i++) {
            float level;
            if (playing || beatAnim > 0.05f) {
                float phase = time * (3.6f + i * 0.8f) + i * 1.6f;
                float slow = (float) Math.sin(time * (1.4f + i * 0.35f) + i);
                level = (float) (0.45 + 0.38 * Math.sin(phase) + 0.17 * slow);
                level = MathHelper.clamp(level, 0.0f, 1.0f) * beatAnim;
            } else {
                level = 0.12f;
            }
            float h = minHeight + (maxHeight - minHeight) * level;
            float bx = right - 4 * barWidth - 3 * gap + i * (barWidth + gap);
            float by = centerY - h * 0.5f;

            int col = ColorUtil.interpolateColor(0xFFF2F2F7, accent, 0.35f);
            RenderUtil.Render2D.rect(bx, by, barWidth, h, withAlpha(col, animT), barWidth * 0.5f);
        }
    }

    private void drawLyricText(
            String text,
            float textLeft, float textCenterY, float textAreaWidth,
            long positionMs, boolean hasSyncedLyrics, boolean demoMode,
            float dt, float animT
    ) {
        if (text.isEmpty()) {
            return;
        }

        if (!text.equals(lastLine)) {
            lastLine = text;
            lineTransition = 0.0f;
        }
        lineTransition = MathHelper.clamp(lineTransition + dt * 4.5f, 0.0f, 1.0f);
        float lift = (1.0f - lineTransition) * 2.5f;
        float actualY = textCenterY - 3.6f + lift;
        float tAlpha = animT * (0.35f + 0.65f * lineTransition);

        float fullWidth = measureCachedLyricWidth(text);

        if (!hasSyncedLyrics) {
            if (fullWidth <= textAreaWidth) {
                Fonts.sf_regular.draw(text, textLeft, actualY, TEXT_SIZE, withAlpha(0xFFF5F5F7, tAlpha));
            } else {
                float overflow = fullWidth - textAreaWidth;
                double scrollTime = (System.currentTimeMillis() % 6000L) / 6000.0;
                float scroll = (float) (0.5 - 0.5 * Math.cos(scrollTime * Math.PI * 2.0)) * overflow;
                Scissor.enable(textLeft, actualY - 2.0f, textAreaWidth, 12.0f);
                Fonts.sf_regular.draw(text, textLeft - scroll, actualY, TEXT_SIZE, withAlpha(0xFFF5F5F7, tAlpha));
                Scissor.disable();
            }
            return;
        }

        float ratio = demoMode
                ? (float) ((System.currentTimeMillis() % 4500L) / 4500.0)
                : MathHelper.clamp(Lyrics.progress(positionMs), 0.0f, 1.0f);
        float sungWidth = MathHelper.clamp(ratio * fullWidth, 0.0f, fullWidth);

        if (fullWidth <= textAreaWidth) {
            Fonts.sf_regular.draw(text, textLeft, actualY, TEXT_SIZE, withAlpha(0xFF8E8E93, tAlpha));

            if (sungWidth > 0.5f) {
                Scissor.enable(textLeft, actualY - 2.0f, sungWidth, 12.0f);
                Fonts.sf_regular.draw(text, textLeft, actualY, TEXT_SIZE, withAlpha(0xFFFFFFFF, tAlpha));
                Scissor.disable();
            }
        } else {
            float scroll = MathHelper.clamp(sungWidth - textAreaWidth * 0.35f, 0.0f, fullWidth - textAreaWidth);
            Scissor.enable(textLeft, actualY - 2.0f, textAreaWidth, 12.0f);

            Fonts.sf_regular.draw(text, textLeft - scroll, actualY, TEXT_SIZE, withAlpha(0xFF8E8E93, tAlpha));

            float activeW = MathHelper.clamp(sungWidth - scroll, 0.0f, textAreaWidth);
            if (activeW > 0.5f) {
                Scissor.enable(textLeft, actualY - 2.0f, activeW, 12.0f);
                Fonts.sf_regular.draw(text, textLeft - scroll, actualY, TEXT_SIZE, withAlpha(0xFFFFFFFF, tAlpha));
                Scissor.disable();
            }
            Scissor.disable();
        }
    }

    private void drawProgressBar(float x, float y, float width, long positionMs, long durationMs, float dt, float animT) {
        float target = durationMs > 0L ? MathHelper.clamp(positionMs / (float) durationMs, 0.0f, 1.0f) : 0.0f;
        smoothProgress = MathHelper.clamp(smoothProgress + (target - smoothProgress) * dt * 10.0f, 0.0f, 1.0f);

        float barH = 1.8f;
        RenderUtil.Render2D.rect(x, y, width, barH, withAlpha(0xFFFFFFFF, 0.14f * animT), barH * 0.5f);

        float fillW = width * smoothProgress;
        if (fillW > 0.5f) {
            RenderUtil.Render2D.rect(x, y, fillW, barH, withAlpha(0xFFFFFFFF, 0.90f * animT), barH * 0.5f);
        }
    }

    private String resolveText(long positionMs, String title, String artist, boolean demo) {
        if (demo) {
            long cycleMs = positionMs % 18000L;
            if (cycleMs < 4500L) {
                return "пасста паста енд...";
            } else if (cycleMs < 6500L) {
                return "...";
            } else if (cycleMs < 11000L) {
                return "я кручу эти роллы...";
            } else if (cycleMs < 13000L) {
                return "...";
            } else if (cycleMs < 16500L) {
                return "Apple on top...";
            } else {
                return "...";
            }
        }
        Lyrics.Line line = Lyrics.current(positionMs);
        if (line != null && !line.text().isBlank()) {
            return sanitize(line.text());
        }
        if (Lyrics.has()) {
            return "...";
        }
        if (!title.isEmpty()) {
            if (!title.equals(cachedRawTitle) || !artist.equals(cachedRawArtist)) {
                cachedRawTitle = title;
                cachedRawArtist = artist;
                cachedTrackLabel = sanitize(artist.isEmpty() ? title : title + " - " + artist);
            }
            return cachedTrackLabel;
        }
        return "...";
    }

    private float measureCachedLyricWidth(String text) {
        if (!text.equals(cachedLyricKey)) {
            cachedLyricKey = text;
            cachedLyricWidth = Fonts.sf_regular.getWidth(text, TEXT_SIZE);
        }
        return cachedLyricWidth;
    }

    private static String sanitize(String text) {
        if (text == null) {
            return "";
        }
        String swapped = text
                .replace('–', '-').replace('—', '-').replace('−', '-')
                .replace('‘', '\'').replace('’', '\'').replace('ʼ', '\'')
                .replace('“', '"').replace('”', '"').replace('«', '"').replace('»', '"')
                .replace('·', '-').replace('•', '-')
                .replace("…", "...")
                .replace('\uFEFF', ' ')
                .trim();
        StringBuilder builder = new StringBuilder(swapped.length());
        for (int offset = 0; offset < swapped.length();) {
            int codePoint = swapped.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (!Character.isISOControl(codePoint)) {
                builder.appendCodePoint(codePoint);
            }
        }
        return builder.toString().replaceAll("\\s{2,}", " ").trim();
    }

    private static String formatTrackTime(long millis) {
        long seconds = Math.max(0L, millis / 1000L);
        return String.format(Locale.US, "%02d:%02d", seconds / 60L, seconds % 60L);
    }

    private static float approach(float current, float target, float speed, float dt) {
        return current + (target - current) * Math.min(1.0f, dt * speed);
    }

    private static int withAlpha(int color, float alpha01) {
        int a = MathHelper.clamp(Math.round(alpha01 * 255.0f), 0, 255);
        return (color & 0x00FFFFFF) | (a << 24);
    }
}
