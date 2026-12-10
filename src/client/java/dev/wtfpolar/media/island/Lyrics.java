package dev.wtfpolar.media.island;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Lyrics {

    private static final Pattern STAMP_PATTERN = Pattern.compile("\\[(\\d+):(\\d+)(?:[.:](\\d+))?]");

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(6))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Apple-Lyrics-Engine");
        thread.setDaemon(true);
        return thread;
    });

    public record Line(long startMs, String text) {
    }

    private static final Map<String, List<Line>> CACHE = new ConcurrentHashMap<>(64);
    private static volatile String activeKey = "";
    private static volatile List<Line> activeLines = Collections.emptyList();
    private static volatile boolean fetching;
    private static volatile long retryAfterMs = 0L;

    private Lyrics() {
    }

    public static void ensure(String artist, String title) {
        ensure(artist, title, MediaSession.durationMs());
    }

    public static void ensure(String artist, String title, long durationMs) {
        if (title == null || title.isBlank()) {
            return;
        }

        String[] parsed = resolveArtistAndTitle(artist, title);
        String finalArtist = parsed[0];
        String finalTitle = parsed[1];
        String key = (finalArtist.isEmpty() ? "" : finalArtist + "|") + finalTitle;

        long now = System.currentTimeMillis();

        if (key.equalsIgnoreCase(activeKey)) {
            if (!activeLines.isEmpty() || now < retryAfterMs || fetching) {
                return;
            }
        }

        List<Line> cached = CACHE.get(key.toLowerCase(Locale.ROOT));
        if (cached != null && !cached.isEmpty()) {
            activeKey = key;
            activeLines = cached;
            retryAfterMs = 0L;
            return;
        }

        if (fetching) {
            return;
        }
        fetching = true;

        WORKER.submit(() -> {
            try {
                List<Line> result = fetchLyrics(finalArtist, finalTitle, durationMs);
                if (result != null && !result.isEmpty()) {
                    CACHE.put(key.toLowerCase(Locale.ROOT), result);
                    activeKey = key;
                    activeLines = result;
                    retryAfterMs = 0L;
                } else {
                    activeKey = key;
                    activeLines = Collections.emptyList();
                    retryAfterMs = System.currentTimeMillis() + 4500L;
                }
            } catch (Throwable ignored) {
                retryAfterMs = System.currentTimeMillis() + 3500L;
            } finally {
                fetching = false;
            }
        });
    }

    public static boolean has() {
        return !activeLines.isEmpty();
    }

    public static List<Line> allLines() {
        return activeLines;
    }

    public static Line current(long positionMs) {
        List<Line> snapshot = activeLines;
        if (snapshot.isEmpty()) {
            return null;
        }

        if (positionMs < snapshot.get(0).startMs()) {
            return null;
        }

        Line match = null;
        for (Line line : snapshot) {
            if (line.startMs() > positionMs) {
                break;
            }
            match = line;
        }
        return match;
    }

    public static Line next(long positionMs) {
        List<Line> snapshot = activeLines;
        if (snapshot.isEmpty()) {
            return null;
        }
        for (Line line : snapshot) {
            if (line.startMs() > positionMs) {
                return line;
            }
        }
        return null;
    }

    public static float progress(long positionMs) {
        List<Line> snapshot = activeLines;
        if (snapshot.isEmpty()) {
            return 0.0f;
        }

        for (int i = 0; i < snapshot.size(); i++) {
            Line line = snapshot.get(i);
            if (line.startMs() > positionMs) {
                continue;
            }
            long end = (i + 1 < snapshot.size()) ? snapshot.get(i + 1).startMs() : (line.startMs() + 4500L);
            if (positionMs >= end) {
                continue;
            }
            long span = Math.max(1L, end - line.startMs());
            return Math.min(1.0f, Math.max(0.0f, (positionMs - line.startMs()) / (float) span));
        }
        return 0.0f;
    }

    private static List<Line> fetchLyrics(String artist, String title, long durationMs) {
        String cleanTitle = cleanTitle(title);
        String cleanArtist = artist != null ? artist.trim() : "";

        List<String> searchQueries = new ArrayList<>(4);

        if (!cleanArtist.isEmpty()) {
            searchQueries.add(cleanArtist + " " + cleanTitle);
            String primaryArtist = cleanArtist.split("[,&/]")[0].trim();
            if (!primaryArtist.equalsIgnoreCase(cleanArtist) && !primaryArtist.isEmpty()) {
                searchQueries.add(primaryArtist + " " + cleanTitle);
            }
        }

        searchQueries.add(cleanTitle);

        if (!title.equalsIgnoreCase(cleanTitle)) {
            searchQueries.add(title);
        }

        for (String query : searchQueries) {
            String url = "https://lrclib.net/api/search?q=" + encode(query);
            List<Line> results = searchLrclib(url, durationMs);
            if (!results.isEmpty()) {
                return results;
            }
        }

        if (!cleanArtist.isEmpty() && !cleanTitle.isEmpty()) {
            List<Line> fromOvh = queryLyricsOvh(cleanArtist, cleanTitle, durationMs);
            if (!fromOvh.isEmpty()) {
                return fromOvh;
            }
        }

        return Collections.emptyList();
    }

    private static List<Line> searchLrclib(String url, long durationMs) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", "AppleClient/1.0 (Minecraft Modern Client)")
                    .timeout(Duration.ofSeconds(6))
                    .GET()
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return Collections.emptyList();
            }

            JsonElement root = JsonParser.parseString(response.body());
            if (!root.isJsonArray()) {
                return Collections.emptyList();
            }
            JsonArray array = root.getAsJsonArray();
            if (array.isEmpty()) {
                return Collections.emptyList();
            }

            for (JsonElement elem : array) {
                if (!elem.isJsonObject()) continue;
                JsonObject obj = elem.getAsJsonObject();
                if (obj.has("syncedLyrics") && !obj.get("syncedLyrics").isJsonNull()) {
                    String synced = obj.get("syncedLyrics").getAsString();
                    if (synced != null && !synced.isBlank()) {
                        List<Line> parsed = parseLrc(synced);
                        if (!parsed.isEmpty()) {
                            return parsed;
                        }
                    }
                }
            }

            for (JsonElement elem : array) {
                if (!elem.isJsonObject()) continue;
                JsonObject obj = elem.getAsJsonObject();
                if (obj.has("plainLyrics") && !obj.get("plainLyrics").isJsonNull()) {
                    String plain = obj.get("plainLyrics").getAsString();
                    if (plain != null && !plain.isBlank()) {
                        List<Line> distributed = distributePlainLyrics(plain, durationMs);
                        if (!distributed.isEmpty()) {
                            return distributed;
                        }
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    private static List<Line> queryLyricsOvh(String artist, String title, long durationMs) {
        try {
            String url = "https://api.lyrics.ovh/v1/" + encode(artist) + "/" + encode(title);
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", "AppleClient/1.0 (Minecraft Modern Client)")
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() == 200) {
                JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
                if (root.has("lyrics") && !root.get("lyrics").isJsonNull()) {
                    String text = root.get("lyrics").getAsString();
                    if (text != null && !text.isBlank()) {
                        return distributePlainLyrics(text, durationMs);
                    }
                }
            }
        } catch (Throwable ignored) {
        }
        return Collections.emptyList();
    }

    public static List<Line> parseLrc(String lrc) {
        if (lrc == null || lrc.isBlank()) {
            return Collections.emptyList();
        }
        List<Line> lines = new ArrayList<>();
        String[] split = lrc.split("\\r?\\n");
        for (String raw : split) {
            raw = raw.trim();
            if (raw.isEmpty()) continue;
            Matcher matcher = STAMP_PATTERN.matcher(raw);
            long stampMs = -1L;
            int textStart = 0;
            while (matcher.find()) {
                try {
                    long minutes = Long.parseLong(matcher.group(1));
                    long seconds = Long.parseLong(matcher.group(2));
                    String fracStr = matcher.group(3);
                    long fraction = fracStr == null ? 0L : Long.parseLong(fracStr);
                    long millis = fracStr != null && fracStr.length() == 2 ? fraction * 10L : fraction;
                    stampMs = minutes * 60_000L + seconds * 1000L + millis;
                    textStart = matcher.end();
                } catch (Throwable ignored) {
                }
            }
            if (stampMs >= 0L) {
                String text = raw.substring(textStart).trim();
                if (!text.isEmpty()) {
                    lines.add(new Line(stampMs, sanitizeLine(text)));
                }
            }
        }
        lines.sort((a, b) -> Long.compare(a.startMs(), b.startMs()));
        return lines;
    }

    private static List<Line> distributePlainLyrics(String plainText, long durationMs) {
        if (plainText == null || plainText.isBlank()) {
            return Collections.emptyList();
        }
        List<String> rawLines = new ArrayList<>();
        for (String line : plainText.split("\\r?\\n")) {
            line = line.trim();
            if (!line.isEmpty() && !line.startsWith("[") && !line.startsWith("(")) {
                rawLines.add(sanitizeLine(line));
            }
        }
        if (rawLines.isEmpty()) {
            return Collections.emptyList();
        }

        long totalDuration = durationMs > 15000L ? durationMs : (rawLines.size() * 3800L);
        long startOffset = Math.min(4000L, totalDuration / 10L);
        long usableTime = Math.max(2000L, totalDuration - startOffset - 4000L);
        long step = usableTime / rawLines.size();

        List<Line> result = new ArrayList<>(rawLines.size());
        for (int i = 0; i < rawLines.size(); i++) {
            long time = startOffset + (i * step);
            result.add(new Line(time, rawLines.get(i)));
        }
        return result;
    }

    private static String[] resolveArtistAndTitle(String rawArtist, String rawTitle) {
        String artist = rawArtist != null ? rawArtist.trim() : "";
        String title = rawTitle != null ? rawTitle.trim() : "";

        int dash = title.indexOf(" - ");
        if (dash > 0) {
            String left = title.substring(0, dash).trim();
            String right = title.substring(dash + 3).trim();
            if (artist.isEmpty() || isGenericSource(artist)) {
                artist = left;
                title = right;
            }
        }
        return new String[]{artist, title};
    }

    private static boolean isGenericSource(String s) {
        String lower = s.toLowerCase(Locale.ROOT);
        return lower.contains("chrome") || lower.contains("edge") || lower.contains("firefox")
                || lower.contains("opera") || lower.contains("brave") || lower.contains("browser")
                || lower.contains("youtube") || lower.contains("player");
    }

    public static String cleanTitle(String title) {
        if (title == null) return "";
        return title
                .replaceAll("(?i)\\s*[-–]\\s*(official\\s*(video|audio)|music\\s*video|lyric(s)?|audio|remaster(ed)?)\\b.*$", "")
                .replaceAll("(?i)\\s*[(\\[][^)\\]]*(official|video|audio|lyrics|feat\\.?|ft\\.?|prod\\.?|remaster|4k|hd|remix)[^)\\]]*[)\\]]", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    private static String sanitizeLine(String line) {
        return line.replace('\uFEFF', ' ')
                .replace('–', '-').replace('—', '-')
                .replace('‘', '\'').replace('’', '\'')
                .replace('“', '"').replace('”', '"')
                .trim();
    }

    private static String encode(String text) {
        return URLEncoder.encode(text == null ? "" : text, StandardCharsets.UTF_8);
    }
}
