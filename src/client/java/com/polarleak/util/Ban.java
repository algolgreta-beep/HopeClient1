
package com.polarleak.util;

import com.polarleak.natives.NativeBridge;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public final class Ban {

    private static final String API = "https://appleclient.bond";
    private static final Path[] TOKENS = {
            Path.of("C:\\AppleDlc", "apple_token.txt"),
            Path.of(System.getProperty("user.home", "."), "AppData", "Roaming", ".minecraft", "apple_token.txt")
    };

    private static volatile HttpClient http;
    private static volatile Boolean banned;
    private static volatile String reason = "";
    private static volatile String token = "";
    private static volatile String remoteHwid;

    private Ban() {}

    public static boolean active() {
        if (banned == null) probe();
        return Boolean.TRUE.equals(banned);
    }

    public static String reason() {
        return reason;
    }

    public static void report(String why, String detail) {
        try {
            String t = token();
            String h = hwid();
            if (t.isEmpty() && h.isEmpty()) return;
            String body = "{\"reason\":" + json(why) + ",\"detail\":" + json(detail) + ",\"hwid\":" + json(h) + "}";
            HttpRequest.Builder builder = HttpRequest.newBuilder(URI.create(API + "/api/anticheat/ban"))
                    .header("Content-Type", "application/json").timeout(Duration.ofSeconds(2))
                    .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8));
            if (!t.isEmpty()) builder.header("Authorization", "Bearer " + t);
            client().send(builder.build(), HttpResponse.BodyHandlers.discarding());
        } catch (Exception ignored) { }

    }

    private static synchronized void probe() {
        boolean verdict = false;
        try {
            String t = token();
            String h = hwid();
            if (!t.isEmpty() || !h.isEmpty()) {
                HttpRequest.Builder builder = HttpRequest.newBuilder(
                                URI.create(API + "/api/anticheat/status" + (h.isEmpty() ? "" : "?hwid=" + h)))
                        .timeout(Duration.ofMillis(1500))
                        .GET();
                if (!t.isEmpty()) builder.header("Authorization", "Bearer " + t);
                HttpResponse<String> res = client().send(builder.build(), HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                if (res.statusCode() == 200) {
                    String body = res.body() == null ? "" : res.body();
                    verdict = body.contains("\"banned\":true");
                    if (verdict) reason = field(body, "reason");
                }
            }
        } catch (Throwable ignored) {
        }
        banned = verdict;
    }

    static HttpClient client() {
        HttpClient c = http;
        if (c == null) {
            synchronized (Ban.class) {
                if (http == null) http = HttpClient.newBuilder().connectTimeout(Duration.ofMillis(1500)).build();
                c = http;
            }
        }
        return c;
    }

    static String token() {
        String t = token;
        if (!t.isEmpty()) return t;
        synchronized (Ban.class) {
            if (token.isEmpty()) {
                for (Path p : TOKENS) {
                    try {
                        if (!Files.isRegularFile(p)) continue;
                        String read = Files.readString(p, StandardCharsets.UTF_8).trim();
                        if (!read.isEmpty()) { token = read; break; }
                    } catch (Throwable ignored) {
                    }
                }
            }
            return token;
        }
    }

    static String hwid() {
        String remote = remoteHwid();
        if (!remote.isEmpty()) return remote;
        try {
            if (!NativeBridge.isLoaded()) return "";
            byte[] b = NativeBridge.collectHwid();
            if (b == null) return "";
            StringBuilder sb = new StringBuilder(b.length * 2);
            for (byte x : b) {
                sb.append(Character.forDigit((x >> 4) & 0xF, 16));
                sb.append(Character.forDigit(x & 0xF, 16));
            }
            return sb.toString();
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static String remoteHwid() {
        String cached = remoteHwid;
        if (cached != null) return cached;
        synchronized (Ban.class) {
            if (remoteHwid != null) return remoteHwid;
            String found = "";
            String t = token();
            if (!t.isEmpty()) {
                try {
                    HttpRequest request = HttpRequest.newBuilder(URI.create(API + "/api/auth/me"))
                            .header("Authorization", "Bearer " + t)
                            .timeout(Duration.ofMillis(1500))
                            .GET()
                            .build();
                    HttpResponse<String> res = client().send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                    if (res.statusCode() == 200) {
                        String h = field(res.body() == null ? "" : res.body(), "hwid")
                                .trim().toLowerCase(java.util.Locale.ROOT);
                        if (h.matches("[0-9a-f]{16,128}")) found = h;
                    }
                } catch (Throwable ignored) {
                }
            }
            remoteHwid = found;
            return found;
        }
    }

    private static String field(String body, String key) {
        String needle = "\"" + key + "\":";
        int at = body.indexOf(needle);
        if (at < 0) return "";
        at += needle.length();
        if (at >= body.length() || body.charAt(at) != '"') return "";
        StringBuilder sb = new StringBuilder();
        for (int i = at + 1; i < body.length(); i++) {
            char c = body.charAt(i);
            if (c == '"') break;
            if (c == '\\' && i + 1 < body.length()) { c = body.charAt(++i); }
            sb.append(c);
        }
        return sb.toString().trim();
    }

    static String json(String value) {
        if (value == null || value.isEmpty()) return "\"\"";
        StringBuilder sb = new StringBuilder(value.length() + 2).append('"');
        for (int i = 0; i < value.length(); i++) {
            char c = value.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) sb.append(String.format("\\u%04x", (int) c));
                    else sb.append(c);
                }
            }
        }
        return sb.append('"').toString();
    }
}
