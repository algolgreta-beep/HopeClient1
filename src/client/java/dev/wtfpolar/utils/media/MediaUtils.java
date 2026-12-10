package dev.wtfpolar.utils.media;

import dev.redstones.mediaplayerinfo.IMediaSession;
import dev.redstones.mediaplayerinfo.MediaInfo;
import dev.redstones.mediaplayerinfo.MediaPlayerInfo;

import java.util.Comparator;
import java.util.List;

public final class MediaUtils {

    public enum Status {
        PLAYING, PAUSED
    }

    public static final class CurrentMedia {
        public final String title;
        public final String artist;
        public final Status status;
        public final long position;
        public final long duration;

        public CurrentMedia(String title, String artist, Status status, long position, long duration) {
            this.title = title;
            this.artist = artist;
            this.status = status;
            this.position = position;
            this.duration = duration;
        }
    }

    private static volatile CurrentMedia cached = null;
    private static volatile boolean started = false;

    private MediaUtils() {}

    public static CurrentMedia getCurrentMedia() {
        if (!started) {
            started = true;
            Thread thread = new Thread(MediaUtils::pollLoop, "KineticLyrics-Media");
            thread.setDaemon(true);
            thread.start();
        }
        return cached;
    }

    private static void pollLoop() {
        while (true) {
            try {
                cached = queryMedia();
            } catch (Throwable ignored) {
            }

            try {
                Thread.sleep(100);
            } catch (InterruptedException e) {
                return;
            }
        }
    }

    private static CurrentMedia queryMedia() {
        List<IMediaSession> sessions = MediaPlayerInfo.Instance.getMediaSessions();
        if (sessions == null || sessions.isEmpty()) {
            return null;
        }

        IMediaSession session = sessions.stream()
                .max(Comparator.comparingInt(s -> {
                    try {
                        return s.getMedia().getPlaying() ? 1 : 0;
                    } catch (Exception e) {
                        return 0;
                    }
                }))
                .orElse(null);
        if (session == null) {
            return null;
        }

        MediaInfo info = session.getMedia();
        if (info == null) {
            return null;
        }

        long dur = info.getDuration();
        long pos = info.getPosition();
        if (dur > 0 && dur < 10000) {
            dur *= 1000L;
        }
        if (pos > 0 && pos < 10000) {
            pos *= 1000L;
        }

        return new CurrentMedia(
                info.getTitle(),
                info.getArtist(),
                info.getPlaying() ? Status.PLAYING : Status.PAUSED,
                pos,
                dur
        );
    }
}
