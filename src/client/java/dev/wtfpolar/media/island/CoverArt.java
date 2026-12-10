package dev.wtfpolar.media.island;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.imageio.ImageIO;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class CoverArt {

    private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(4))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "Apple-CoverArt-Worker");
        thread.setDaemon(true);
        return thread;
    });

    private static final Map<String, byte[]> CACHE = new ConcurrentHashMap<>(32);
    private static final Map<String, Long> NEXT_RETRY_AT = new ConcurrentHashMap<>(32);
    private static final long RETRY_DELAY_MS = 15_000L;
    private static volatile String activeKey = "";
    private static volatile byte[] activeBytes;

    private CoverArt() {
    }

    public static synchronized void ensure(String artist, String title) {
        if (title == null || title.isBlank()) {
            return;
        }
        String cleanArtist = artist == null ? "" : artist.trim();
        String cleanTitle = title.trim();
        String key = cleanArtist + "|" + cleanTitle;
        String cacheKey = key.toLowerCase(Locale.ROOT);
        boolean trackChanged = !key.equalsIgnoreCase(activeKey);
        byte[] cached = CACHE.get(cacheKey);
        if (trackChanged) {
            activeKey = key;
            activeBytes = cached;
        }
        if (cached != null) {
            return;
        }

        long now = System.currentTimeMillis();
        if (now < NEXT_RETRY_AT.getOrDefault(cacheKey, 0L)) {
            return;
        }
        NEXT_RETRY_AT.put(cacheKey, now + RETRY_DELAY_MS);

        WORKER.submit(() -> {
            try {
                byte[] data = normalizeToSquarePng(fetchCoverBytes(cleanArtist, cleanTitle));
                if (data != null && data.length > 0) {
                    CACHE.put(cacheKey, data);
                    NEXT_RETRY_AT.remove(cacheKey);
                    if (key.equalsIgnoreCase(activeKey)) {
                        activeBytes = data;
                    }
                }
            } catch (Throwable ignored) {
            }
        });
    }

    public static byte[] bytes() {
        return activeBytes;
    }

    public static byte[] bytesFor(String artist, String title) {
        if (title == null || title.isBlank()) {
            return null;
        }
        String cleanArtist = artist == null ? "" : artist.trim();
        String key = (cleanArtist + "|" + title.trim()).toLowerCase(Locale.ROOT);
        byte[] cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        if (key.equalsIgnoreCase(activeKey)) {
            return activeBytes;
        }
        return null;
    }

    public static String activeKey() {
        return activeKey;
    }

    public static void putDirect(String key, byte[] bytes) {
        if (key == null || bytes == null || bytes.length == 0) {
            return;
        }
        byte[] normalized = normalizeToSquarePng(bytes);
        if (normalized == null) {
            return;
        }
        CACHE.put(key.toLowerCase(Locale.ROOT), normalized);
        if (key.equalsIgnoreCase(activeKey) || activeKey.isEmpty()) {
            activeKey = key;
            activeBytes = normalized;
        }
    }

    private static byte[] normalizeToSquarePng(byte[] raw) {
        if (raw == null || raw.length == 0) {
            return null;
        }
        try {
            BufferedImage src = ImageIO.read(new ByteArrayInputStream(raw));
            if (src == null || src.getWidth() <= 0 || src.getHeight() <= 0) {
                return null;
            }
            int srcW = src.getWidth();
            int srcH = src.getHeight();
            int cropSize = Math.min(srcW, srcH);
            int cropX = (srcW - cropSize) / 2;
            int cropY = (srcH - cropSize) / 2;
            int targetSize = Math.min(256, cropSize);

            BufferedImage formatted = new BufferedImage(targetSize, targetSize, BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = formatted.createGraphics();
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
            g.drawImage(src, 0, 0, targetSize, targetSize, cropX, cropY, cropX + cropSize, cropY + cropSize, null);
            g.dispose();

            ByteArrayOutputStream out = new ByteArrayOutputStream(16384);
            if (ImageIO.write(formatted, "png", out)) {
                return out.toByteArray();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static byte[] fetchCoverBytes(String artist, String title) {
        String cleanTitle = cleanTitle(title);
        String cleanArtist = cleanArtist(artist);

        if (cleanArtist.isEmpty()) {
            int dash = cleanTitle.indexOf(" - ");
            if (dash <= 0) {
                dash = cleanTitle.indexOf(" — ");
            }
            if (dash > 0) {
                cleanArtist = cleanArtist(cleanTitle.substring(0, dash));
                cleanTitle = cleanTitle(cleanTitle.substring(dash + 3));
            }
        }

        byte[] fromDeezer = fetchFromDeezer(cleanArtist, cleanTitle);
        if (fromDeezer != null && fromDeezer.length > 0) {
            return fromDeezer;
        }

        byte[] fromItunes = fetchFromItunes(cleanArtist, cleanTitle);
        if (fromItunes != null && fromItunes.length > 0) {
            return fromItunes;
        }

        int comma = cleanArtist.indexOf(',');
        if (comma > 0) {
            String primaryArtist = cleanArtist.substring(0, comma).trim();
            byte[] primary = fetchFromDeezer(primaryArtist, cleanTitle);
            if (primary != null && primary.length > 0) {
                return primary;
            }
            primary = fetchFromItunes(primaryArtist, cleanTitle);
            if (primary != null && primary.length > 0) {
                return primary;
            }
        }

        if (!cleanArtist.isEmpty() && !cleanTitle.isEmpty()) {
            byte[] titleOnly = fetchFromDeezer("", cleanTitle);
            if (titleOnly != null && titleOnly.length > 0) {
                return titleOnly;
            }
            byte[] titleItunes = fetchFromItunes("", cleanTitle);
            if (titleItunes != null && titleItunes.length > 0) {
                return titleItunes;
            }
        }

        return null;
    }

    private static String cleanArtist(String artist) {
        if (artist == null) {
            return "";
        }
        return artist
                .replaceAll("(?i)\\s*-\\s*topic$", "")
                .replaceAll("(?i)\\s*VEVO$", "")
                .trim();
    }

    private static byte[] fetchFromDeezer(String artist, String title) {
        try {
            String query = (artist.isEmpty() ? "" : artist + " ") + title;
            String url = "https://api.deezer.com/search?limit=8&q=" + encode(query);

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", "AppleClient/1.0 (Minecraft Modern Client)")
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return null;
            }

            JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
            if (!root.has("data")) {
                return null;
            }
            JsonArray data = root.getAsJsonArray("data");
            if (data.isEmpty()) {
                return null;
            }

            JsonObject track = bestDeezerMatch(data, artist, title);
            if (track == null) {
                return null;
            }
            if (!track.has("album")) {
                return null;
            }
            JsonObject album = track.getAsJsonObject("album");

            String imageUrl = null;
            if (album.has("cover_xl")) {
                imageUrl = album.get("cover_xl").getAsString();
            } else if (album.has("cover_big")) {
                imageUrl = album.get("cover_big").getAsString();
            } else if (album.has("cover_medium")) {
                imageUrl = album.get("cover_medium").getAsString();
            }

            if (imageUrl != null && !imageUrl.isBlank()) {
                return downloadImage(imageUrl);
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static JsonObject bestDeezerMatch(JsonArray tracks, String artist, String title) {
        String wantedTitle = normalizeForMatch(cleanTitle(title));
        String wantedArtist = normalizeForMatch(artist);
        JsonObject best = null;
        int bestScore = Integer.MIN_VALUE;
        for (JsonElement element : tracks) {
            if (!element.isJsonObject()) continue;
            JsonObject candidate = element.getAsJsonObject();
            String candidateTitle = candidate.has("title") ? candidate.get("title").getAsString() : "";
            String candidateArtist = candidate.has("artist") && candidate.getAsJsonObject("artist").has("name")
                    ? candidate.getAsJsonObject("artist").get("name").getAsString() : "";
            String normalizedTitle = normalizeForMatch(candidateTitle);
            String normalizedArtist = normalizeForMatch(candidateArtist);
            int score = 0;
            if (!wantedTitle.isEmpty() && normalizedTitle.equals(wantedTitle)) score += 8;
            else if (!wantedTitle.isEmpty() && (normalizedTitle.contains(wantedTitle) || wantedTitle.contains(normalizedTitle))) score += 3;
            if (!wantedArtist.isEmpty() && normalizedArtist.equals(wantedArtist)) score += 6;
            else if (!wantedArtist.isEmpty() && (normalizedArtist.contains(wantedArtist) || wantedArtist.contains(normalizedArtist))) score += 2;
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return bestScore > 0 ? best : null;
    }

    private static String normalizeForMatch(String value) {
        return value == null ? "" : value.toLowerCase(Locale.ROOT)
                .replaceAll("[^\\p{L}\\p{N}]", "");
    }

    private static byte[] fetchFromItunes(String artist, String title) {
        try {
            String query = (artist.isEmpty() ? "" : artist + " ") + title;
            String url = "https://itunes.apple.com/search?media=music&entity=song&limit=10&term=" + encode(query);

            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", "AppleClient/1.0 (Minecraft Modern Client)")
                    .timeout(Duration.ofSeconds(4))
                    .GET()
                    .build();

            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() != 200) {
                return null;
            }

            JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
            if (!root.has("results")) {
                return null;
            }
            JsonArray results = root.getAsJsonArray("results");
            if (results.isEmpty()) {
                return null;
            }

            JsonObject best = bestItunesMatch(results, artist, title);
            if (best != null && best.has("artworkUrl100")) {
                String art = best.get("artworkUrl100").getAsString();
                if (art != null && !art.isBlank()) {
                    art = art.replace("100x100bb", "600x600bb");
                    return downloadImage(art);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    private static JsonObject bestItunesMatch(JsonArray results, String artist, String title) {
        String wantedTitle = normalizeForMatch(cleanTitle(title));
        String wantedArtist = normalizeForMatch(artist);
        JsonObject best = null;
        int bestScore = Integer.MIN_VALUE;
        for (JsonElement element : results) {
            if (!element.isJsonObject()) continue;
            JsonObject candidate = element.getAsJsonObject();
            String candidateTitle = candidate.has("trackName") ? candidate.get("trackName").getAsString() : "";
            String candidateArtist = candidate.has("artistName") ? candidate.get("artistName").getAsString() : "";
            String normalizedTitle = normalizeForMatch(candidateTitle);
            String normalizedArtist = normalizeForMatch(candidateArtist);
            int score = 0;
            if (!wantedTitle.isEmpty() && normalizedTitle.equals(wantedTitle)) score += 8;
            else if (!wantedTitle.isEmpty() && (normalizedTitle.contains(wantedTitle) || wantedTitle.contains(normalizedTitle))) score += 3;
            if (!wantedArtist.isEmpty() && normalizedArtist.equals(wantedArtist)) score += 6;
            else if (!wantedArtist.isEmpty() && (normalizedArtist.contains(wantedArtist) || wantedArtist.contains(normalizedArtist))) score += 2;
            if (score > bestScore) {
                bestScore = score;
                best = candidate;
            }
        }
        return bestScore > 0 ? best : null;
    }

    private static byte[] downloadImage(String url) {
        try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                    .header("User-Agent", "AppleClient/1.0 (Minecraft Modern Client)")
                    .timeout(Duration.ofSeconds(5))
                    .GET()
                    .build();

            HttpResponse<byte[]> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() == 200 && response.body() != null && response.body().length > 100) {
                return response.body();
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static String cleanTitle(String title) {
        if (title == null) {
            return "";
        }
        return title
                .replaceAll("(?i)\\s*[-–]\\s*(official\\s*(video|audio)|music\\s*video|lyric(s)?|audio|remaster(ed)?)\\b.*$", "")
                .replaceAll("(?i)\\s*[(\\[][^)\\]]*(official|video|audio|lyrics|feat\\.?|ft\\.?|prod\\.?|remaster|4k|hd)[^)\\]]*[)\\]]", "")
                .replaceAll("\\s{2,}", " ")
                .trim();
    }

    private static String encode(String text) {
        return URLEncoder.encode(text == null ? "" : text, StandardCharsets.UTF_8);
    }
}
