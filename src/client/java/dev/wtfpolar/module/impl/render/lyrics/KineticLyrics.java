package dev.wtfpolar.module.impl.render.lyrics;

import net.minecraft.client.render.Camera;
import net.minecraft.util.math.Vec3d;
import dev.wtfpolar.manager.event_impl.EventDisplay;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.media.MediaUtils;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;

@ModuleInfo(
        name = "KineticLyrics",
        desc = "Рендерит слова трека в пространстве вокруг игрока",
        category = Category.RENDER
)
public class KineticLyrics extends Module {

    public final ModeSetting animation = new ModeSetting(this, "Animation", "LyricFlow", "Typewriter", "PopScale", "KineticSlide", "Fade");
    public final ModeSetting colorMode = new ModeSetting(this, "Color", "Theme", "ThemeGradient", "White");
    public final ModeSetting fontMode = new ModeSetting(this, "Font", "Bold", "Medium", "Regular");
    public final ModeSetting splitMode = new ModeSetting(this, "Split Mode", "SmartSplit", "FullLine");
    public final SliderSetting maxLines = new SliderSetting(this, "Max Lines", 3.0f, 1.0f, 6.0f, 1.0f);
    public final SliderSetting minDistance = new SliderSetting(this, "Min Distance", 2.0f, 1.2f, 4.0f, 0.1f);
    public final SliderSetting maxDistance = new SliderSetting(this, "Max Distance", 4.5f, 2.0f, 7.0f, 0.1f);
    public final SliderSetting arcSpread = new SliderSetting(this, "Arc Spread", 70.0f, 20.0f, 85.0f, 5.0f);
    public final SliderSetting floatHeight = new SliderSetting(this, "Float Height", 0.5f, 0.1f, 2.0f, 0.1f);
    public final SliderSetting timeOffset = new SliderSetting(this, "Offset (ms)", 0.0f, -5000.0f, 5000.0f, 50.0f);
    public final BooleanSetting debugMode = new BooleanSetting(this, "Debug Mode", false);
    public final ModeSetting source = new ModeSetting(this, "Source", "MediaTransport", "Manual");

    private final List<LyricLine> rawLyrics = new ArrayList<>();
    private final List<LyricLine> lyricsQueue = new ArrayList<>();
    private final List<LyricParticle3D> activeParticles = new CopyOnWriteArrayList<>();
    private int currentLyricIndex = 0;

    private long internalAudioClockMs = 0L;
    private long lastUpdateRealTimeMs = 0L;
    private long lastWindowsReportedPosMs = 0L;
    private long lastEffectiveAudioTimeMs = 0L;
    private long trackStartTimeSys = 0L;
    private boolean isPlaying = false;

    private String lastTrackKey = "";
    private String currentTrackTitle = "";
    private String currentTrackArtist = "";

    @Override
    protected void onEnable() {
        super.onEnable();
        resetPlaybackState();
    }

    @Override
    protected void onDisable() {
        super.onDisable();
        resetPlaybackState();
    }

    private void resetPlaybackState() {
        activeParticles.clear();
        rawLyrics.clear();
        lyricsQueue.clear();
        lastTrackKey = "";
        currentTrackTitle = "";
        currentTrackArtist = "";
        currentLyricIndex = 0;
        internalAudioClockMs = 0L;
        lastEffectiveAudioTimeMs = 0L;
        lastUpdateRealTimeMs = System.currentTimeMillis();
        trackStartTimeSys = System.currentTimeMillis();
        lastWindowsReportedPosMs = 0L;
        isPlaying = false;
    }

    public void playTrack(String trackName, String artistName) {
        this.currentTrackTitle = trackName != null ? trackName.trim() : "";
        this.currentTrackArtist = artistName != null ? artistName.trim() : "";
        this.lastTrackKey = (currentTrackTitle + " - " + currentTrackArtist).toLowerCase();

        activeParticles.clear();
        rawLyrics.clear();
        lyricsQueue.clear();
        currentLyricIndex = 0;
        internalAudioClockMs = 0L;
        lastEffectiveAudioTimeMs = 0L;
        trackStartTimeSys = System.currentTimeMillis();
        lastUpdateRealTimeMs = System.currentTimeMillis();
        lastWindowsReportedPosMs = 0L;
        isPlaying = false;

        String expectedKey = this.lastTrackKey;

        LrcLibClient.fetchLyricsAsync(currentTrackTitle, currentTrackArtist, debugMode.getValue()).thenAccept(lines -> {
            if (!this.lastTrackKey.equalsIgnoreCase(expectedKey)) {
                return;
            }

            activeParticles.clear();
            rawLyrics.clear();
            lyricsQueue.clear();
            rawLyrics.addAll(lines);
            rebuildLyricsQueue();
            currentLyricIndex = 0;
            isPlaying = !lyricsQueue.isEmpty();
        });
    }

    private void rebuildLyricsQueue() {
        lyricsQueue.clear();
        if (splitMode.is("SmartSplit")) {
            lyricsQueue.addAll(LyricLineSplitter.splitLongLines(rawLyrics));
        } else {
            lyricsQueue.addAll(rawLyrics);
        }
    }

    @EventHandler
    public void onUpdate(EventUpdate e) {
        if (!isEnabled() || mc.player == null) return;
        syncPlaybackTime();
    }

    public void syncPlaybackTime() {
        if (!isEnabled() || mc.player == null) return;

        long now = System.currentTimeMillis();
        long dt = (lastUpdateRealTimeMs > 0) ? (now - lastUpdateRealTimeMs) : 0;
        lastUpdateRealTimeMs = now;

        if (source.is("MediaTransport")) {
            MediaUtils.CurrentMedia media = MediaUtils.getCurrentMedia();
            if (media != null && media.title != null && !media.title.isBlank() && !media.title.equalsIgnoreCase("Unknown")) {
                String title = media.title.trim();
                String artist = media.artist != null ? media.artist.trim() : "";
                String key = (title + " - " + artist).toLowerCase();

                if (!key.equalsIgnoreCase(lastTrackKey)) {
                    playTrack(title, artist);
                    return;
                }

                if (!isPlaying && !lyricsQueue.isEmpty()) {
                    isPlaying = true;
                }

                if (now - trackStartTimeSys > 1500L && media.position > 0 && Math.abs(media.position - lastWindowsReportedPosMs) > 1500L) {
                    lastWindowsReportedPosMs = media.position;
                    internalAudioClockMs = media.position;
                }

                boolean isPaused = (media.status == MediaUtils.Status.PAUSED);
                if (!isPaused) {
                    internalAudioClockMs += dt;
                }

                long effectiveAudioTime = Math.max(0, internalAudioClockMs + timeOffset.getValue().longValue());

                if (Math.abs(effectiveAudioTime - lastEffectiveAudioTimeMs) > 1500L) {
                    resyncQueue(effectiveAudioTime);
                }
                lastEffectiveAudioTimeMs = effectiveAudioTime;

                update(effectiveAudioTime);
            } else {
                if (isPlaying) {
                    isPlaying = false;
                    activeParticles.clear();
                }
            }
        }
    }

    private void resyncQueue(long audioTimeMs) {
        activeParticles.clear();
        currentLyricIndex = 0;
        long now = System.currentTimeMillis();

        for (int i = 0; i < lyricsQueue.size(); i++) {
            LyricLine line = lyricsQueue.get(i);
            long nextStartMs = (i + 1 < lyricsQueue.size()) ? lyricsQueue.get(i + 1).timestampMs() : line.timestampMs() + 3500L;
            long durationMs = Math.max(1200L, Math.min(5000L, nextStartMs - line.timestampMs()));

            if (audioTimeMs >= line.timestampMs()) {
                long timeSinceLine = audioTimeMs - line.timestampMs();
                if (timeSinceLine < durationMs) {
                    spawnLyricParticle(line.text(), now - timeSinceLine, durationMs);
                }
                currentLyricIndex = i + 1;
            } else {
                break;
            }
        }
    }

    public void update(long audioTimeMs) {
        if (!isEnabled() || !isPlaying || lyricsQueue.isEmpty() || mc.player == null) return;

        long now = System.currentTimeMillis();

        while (currentLyricIndex < lyricsQueue.size()) {
            LyricLine line = lyricsQueue.get(currentLyricIndex);
            long nextStartMs = (currentLyricIndex + 1 < lyricsQueue.size()) ? lyricsQueue.get(currentLyricIndex + 1).timestampMs() : line.timestampMs() + 3500L;
            long durationMs = Math.max(1400L, Math.min(5500L, nextStartMs - line.timestampMs()));

            if (audioTimeMs >= line.timestampMs()) {
                long timeSinceLine = audioTimeMs - line.timestampMs();
                if (timeSinceLine < durationMs) {
                    spawnLyricParticle(line.text(), now - timeSinceLine, durationMs);
                }
                currentLyricIndex++;
            } else {
                break;
            }
        }

        activeParticles.removeIf(particle -> particle.isDead(now));
    }

    private Vec3d findNonOverlappingSpawnPos(Vec3d headPos, float cameraYaw) {
        double spread = arcSpread.getValue();
        double minD = minDistance.getValue();
        double maxD = Math.max(minD + 0.5, maxDistance.getValue());

        Vec3d bestPos = null;
        double maxMinDistance = -1.0;

        for (int attempt = 0; attempt < 16; attempt++) {
            double randomAngleOffset = ThreadLocalRandom.current().nextDouble(-spread, spread);
            double targetYawDeg = cameraYaw + randomAngleOffset;
            double distance = ThreadLocalRandom.current().nextDouble(minD, maxD);
            double yOffset = ThreadLocalRandom.current().nextDouble(-0.25, 0.55);

            double yawRad = Math.toRadians(targetYawDeg);
            double dirX = -Math.sin(yawRad);
            double dirZ = Math.cos(yawRad);

            double spawnX = headPos.x + (dirX * distance);
            double spawnY = headPos.y + yOffset;
            double spawnZ = headPos.z + (dirZ * distance);
            Vec3d candidate = new Vec3d(spawnX, spawnY, spawnZ);

            if (activeParticles.isEmpty()) {
                return candidate;
            }

            double minDistanceToOthers = Double.MAX_VALUE;
            for (LyricParticle3D active : activeParticles) {
                double d = candidate.distanceTo(active.getBasePosition());
                if (d < minDistanceToOthers) {
                    minDistanceToOthers = d;
                }
            }

            if (minDistanceToOthers >= 1.35) {
                return candidate;
            }

            if (minDistanceToOthers > maxMinDistance) {
                maxMinDistance = minDistanceToOthers;
                bestPos = candidate;
            }
        }

        return bestPos;
    }

    private void spawnLyricParticle(String text, long spawnTimeMs, long durationMs) {
        if (mc.player == null || text == null || text.isBlank()) return;

        Camera camera = mc.gameRenderer.getCamera();
        Vec3d headPos = mc.player.getEyePos();
        float cameraYaw = mc.player.getYaw();

        int maxAllowed = maxLines.getValue().intValue();
        while (activeParticles.size() >= maxAllowed) {
            activeParticles.remove(0);
        }

        Vec3d spawnPos = findNonOverlappingSpawnPos(headPos, cameraYaw);
        if (spawnPos == null) return;

        float riseHeight = floatHeight.getValue();
        activeParticles.add(new LyricParticle3D(text, spawnPos, spawnTimeMs, durationMs, riseHeight));
    }

    private Font getSelectedFont() {
        return switch (fontMode.getValue()) {
            case "Medium" -> Fonts.sf_medium;
            case "Regular" -> Fonts.sf_regular;
            default -> Fonts.sf_bold;
        };
    }

    private int getActiveColorRgb() {
        return switch (colorMode.getValue()) {
            case "Theme" -> ColorUtil.client() & 0x00FFFFFF;
            case "ThemeGradient" -> {
                float ratio = (float) (Math.sin(System.currentTimeMillis() / 450.0) * 0.5 + 0.5);
                yield ColorUtil.interpolate(ColorUtil.client(), ColorUtil.fade(1), ratio) & 0x00FFFFFF;
            }
            default -> 0xFFFFFF;
        };
    }

    @EventHandler
    public void onDisplay(EventDisplay e) {
        if (!isEnabled() || mc.world == null || mc.player == null) return;

        if (!activeParticles.isEmpty()) {
            try {
                Camera camera = mc.gameRenderer.getCamera();
                Font font = getSelectedFont();
                String animMode = animation.getValue();
                int colorRgb = getActiveColorRgb();
                long now = System.currentTimeMillis();

                for (LyricParticle3D particle : activeParticles) {
                    particle.render(camera, font, animMode, colorRgb, now);
                }
            } catch (Throwable ignored) {
            }
        }

        if (debugMode.getValue()) {
            renderDebug();
        }
    }

    private void renderDebug() {
        long displayTimeMs = Math.max(0, internalAudioClockMs + timeOffset.getValue().longValue());
        String titleStr = "Track: " + (currentTrackTitle.isEmpty() ? "None" : currentTrackTitle + " - " + currentTrackArtist);
        String timerInfo = String.format("Audio Time: %02d:%02d.%03d (%d ms)",
                (displayTimeMs / 60_000),
                (displayTimeMs % 60_000) / 1000,
                displayTimeMs % 1000,
                displayTimeMs
        );
        String particlesInfo = String.format("Active 3D Particles: %d", activeParticles.size());
        String statusInfo = String.format("Queue: %d / %d lines", currentLyricIndex, lyricsQueue.size());

        float x = 10.0f;
        float y = 70.0f;

        Fonts.sf_bold.draw("[KineticLyrics Debug]", x, y, 8.0f, 0xFFFF5A5A);
        Fonts.sf_regular.draw(titleStr, x, y + 12, 7.5f, 0xFFDCDCDC);
        Fonts.sf_regular.draw(timerInfo, x, y + 24, 7.5f, 0xFFFFFFFF);
        Fonts.sf_regular.draw(particlesInfo, x, y + 36, 7.5f, 0xFF78FF78);
        Fonts.sf_regular.draw(statusInfo, x, y + 48, 7.5f, 0xFFB4B4FF);
    }
}
