package dev.wtfpolar.cosmetic;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import dev.wtfpolar.cloud.ApiBase;
import dev.wtfpolar.utils.security.NativeGuard;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;

public final class AccountLink {

    private static final Path TOKEN_FILE = Path.of("C:\\AppleDlc", "apple_token.txt");
    private static final Path TOKEN_FILE_LEGACY = Path.of(System.getProperty("user.home"),
            "AppData", "Roaming", ".minecraft", "apple_token.txt");

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .build();

    public static volatile boolean verified = false;
    private static volatile boolean hwidLinked;

    public static boolean isLinked() { return verified || hwidLinked; }

    public static void applyHwidProfile(JsonObject user) {
        if (verified || user == null) return;
        String name = stringField(user, "name");
        if (name.isBlank()) return;
        username = name;
        plan = stringField(user, "plan");
        role = "";
        subUntil = parseSubscriptionUntil(stringField(user, "subscriptionUntil"));
        hwidLinked = true;
        fetchAvatar(user, token);
    }
    public static volatile String username = "";
    public static volatile String plan = "";
    public static volatile String role = "";
    public static volatile long subUntil = 0;
    private static volatile String token = "";
    private static volatile Avatar avatar;
    private record Avatar(String token, URI uri, byte[] bytes) {}

    public static byte[] avatarBytes() {
        Avatar current = avatar;
        return isLinked() && current != null && current.token().equals(token) ? current.bytes() : null;
    }
    private static volatile String launcherUsername = "";
    private static volatile long nextLauncherRead = 0;

    public static String displayName(String minecraftName) {
        if (isLinked() && !username.isBlank()) return username;
        String launcherName = launcherUsername();
        return launcherName.isBlank() ? minecraftName : launcherName;
    }

    public static String launcherUsername() {
        long now = System.currentTimeMillis();
        if (now >= nextLauncherRead) {
            synchronized (AccountLink.class) {
                if (now >= nextLauncherRead) {
                    nextLauncherRead = now + 5_000;
                    try {
                        Path file = null;
                        Path[] roots = new Path[] {
                                FabricLoader.getInstance().getGameDir().resolve("appleclient"),
                                Path.of("C:/AppleDlc/appleclient"),
                                Path.of("C:/AppleDlc/Apple/appleclient"),
                                Path.of("C:/AppleDlc/Apple")
                        };
                        for (Path root : roots) {
                            Path candidate = root.resolve("cosmetics-equipped.json");
                            if (Files.exists(candidate)) {
                                file = candidate;
                                break;
                            }
                        }
                        if (file == null) {
                            launcherUsername = "";
                        } else {
                            JsonObject data = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
                            launcherUsername = data.has("username") && !data.get("username").isJsonNull()
                                    ? data.get("username").getAsString().trim() : "";
                        }
                    } catch (Exception ignored) {
                        launcherUsername = "";
                    }
                }
            }
        }
        return launcherUsername;
    }

    public static String token() {
        return token;
    }

    private static volatile String identityHwid = "";

    public static String identityHwid() {
        String cached = identityHwid;
        if (!cached.isEmpty()) return cached;
        try {
            String value = NativeGuard.hwid();
            if (value != null) identityHwid = value.trim().toLowerCase();
        } catch (Throwable ignored) {
        }
        return identityHwid;
    }

    public static void setToken(String t) {
        token = t == null ? "" : t.trim();
        verified = false;
        if (!token.isEmpty()) checkAsync();
    }

    private AccountLink() {}

    public static void checkAsync() {
        Thread t = new Thread(AccountLink::check, "AppleClient-AccountLink");
        t.setDaemon(true);
        t.start();
    }

    public static boolean subscribed() {
        return isLinked() && subUntil > System.currentTimeMillis();
    }

    private static volatile long nextFileSweep = 0;

    private static void check() {
        try {
            Path file = Files.exists(TOKEN_FILE) ? TOKEN_FILE : TOKEN_FILE_LEGACY;
            if (!Files.exists(file)) {
                nextFileSweep = System.currentTimeMillis() + 30_000;
                return;
            }
            if (System.currentTimeMillis() < nextFileSweep) return;
            nextFileSweep = System.currentTimeMillis() + 30_000;
            String read = Files.readString(file).trim();
            if (read.isEmpty()) return;
            token = read;

            HttpResponse<String> res = ApiBase.send(HTTP,
                    base -> HttpRequest.newBuilder(URI.create(base + "/api/auth/me"))
                            .header("Authorization", "Bearer " + read)
                            .timeout(Duration.ofSeconds(10))
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() != 200) return;

            JsonObject user = JsonParser.parseString(res.body()).getAsJsonObject().getAsJsonObject("user");
            if (user == null) return;

            username = user.has("name") ? user.get("name").getAsString() : "";
            plan = user.has("plan") && !user.get("plan").isJsonNull() ? user.get("plan").getAsString() : "";
            role = user.has("role") && !user.get("role").isJsonNull() ? user.get("role").getAsString() : "";
            subUntil = user.has("subscriptionUntil") && !user.get("subscriptionUntil").isJsonNull()
                    ? parseSubscriptionUntil(user.get("subscriptionUntil").getAsString()) : 0;
            verified = true;

            System.out.println("[Apple] Аккаунт подтверждён: " + username + " (" + plan + ")");

            hwidCheck(read);
            fetchAvatar(user, read);
        } catch (Exception ignored) {
        }
    }

    private static void fetchAvatar(JsonObject user, String accountToken) {
        String filename = stringField(user, "avatar");
        String fallback = stringField(user, "defaultAvatar");
        String path = filename.matches("[A-Za-z0-9._-]+") && !filename.equals(".") && !filename.equals("..")
                ? "/uploads/avatars/" + filename
                : fallback.isBlank() ? "/default-avatar.jpg" : fallback;

        try {
            URI site = URI.create(ApiBase.current());
            URI uri = site.resolve(path).normalize();
            if (!"https".equalsIgnoreCase(uri.getScheme()) || !site.getAuthority().equals(uri.getAuthority())) {
                uri = site.resolve("/default-avatar.jpg");
            }
            Avatar current = avatar;
            if (!accountToken.equals(token) || (current != null
                    && current.token().equals(accountToken) && current.uri().equals(uri))) return;

            HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofSeconds(10)).GET().build();
            HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream body = response.body()) {
                if (response.statusCode() != 200) return;
                int maxBytes = 5 * 1024 * 1024;
                byte[] bytes = body.readNBytes(maxBytes + 1);
                if (bytes.length > 0 && bytes.length <= maxBytes && accountToken.equals(token)) {
                    avatar = new Avatar(accountToken, uri, bytes);
                }
            }
        } catch (Exception ignored) {
        }
    }

    private static String stringField(JsonObject user, String field) {
        var value = user.get(field);
        return value != null && value.isJsonPrimitive() ? value.getAsString() : "";
    }

    static long parseSubscriptionUntil(String value) {
        if (value == null || value.isBlank()) return 0;
        try { return Long.parseLong(value); }
        catch (NumberFormatException ignored) {
            try { return java.time.Instant.parse(value).toEpochMilli(); }
            catch (java.time.format.DateTimeParseException invalid) { return 0; }
        }
    }

    public static void hwidCheck() {
        String t = token;
        if (t == null || t.isEmpty() || !verified) return;
        hwidCheck(t);
    }
    private static void hwidCheck(String token) {
        try {
            String hwid = NativeGuard.hwid();
            if (hwid.isEmpty()) return;

            JsonObject body = new JsonObject();
            body.addProperty("hwid", hwid);
            HttpResponse<String> res = ApiBase.send(HTTP,
                    base -> HttpRequest.newBuilder(URI.create(base + "/api/hwid/check"))
                            .header("Authorization", "Bearer " + token)
                            .header("Content-Type", "application/json")
                            .timeout(Duration.ofSeconds(10))
                            .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            if (res.statusCode() == 403) {
                System.err.println("[Apple] Проверка HWID отклонена; требуется сброс клиентского HWID. Игра не закрывается.");
            }
        } catch (Exception ignored) {
        }
    }
}
