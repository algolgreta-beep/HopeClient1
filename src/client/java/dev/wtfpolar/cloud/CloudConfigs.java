package dev.wtfpolar.cloud;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.wtfpolar.config.ConfigManager;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public final class CloudConfigs {
    public static final String API = ApiBase.PRIMARY;
    public static final String SITE = API + "/cloud/config";

    private static final Gson GSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();

    public static final class Item {
        public int id;
        public String title = "";
        public String description = "";
        public String author = "";
        public String tag = "";
        public String image = "";
        public String createdAt = "";
        public int size;
        public int modules;
        public int downloads;
        public int likes;
        public boolean liked;

        public transient volatile byte[] imageBytes;
        public transient volatile int texture;
        public transient volatile boolean imageTried;
        public transient volatile boolean installing;
    }

    private static final List<Item> ITEMS = new CopyOnWriteArrayList<>();
    private static volatile boolean loading;
    private static volatile boolean loaded;
    private static volatile String error = "";
    private static volatile long lastRefresh;
    private static volatile String message;
    private static volatile String pendingLoad;
    private static volatile boolean guiDirty;

    private CloudConfigs() {
    }

    public static List<Item> items() {
        return ITEMS;
    }

    public static boolean loading() {
        return loading;
    }

    public static boolean loaded() {
        return loaded;
    }

    public static String error() {
        return error;
    }

    public static String takeMessage() {
        String m = message;
        message = null;
        return m;
    }

    public static String takePendingLoad() {
        String name = pendingLoad;
        pendingLoad = null;
        return name;
    }

    public static void refresh(boolean force) {
        if (loading) {
            return;
        }
        if (!force && System.currentTimeMillis() - lastRefresh < 8000L) {
            return;
        }
        loading = true;
        error = "";
        Thread thread = new Thread(CloudConfigs::fetch, "AppleCloud-List");
        thread.setDaemon(true);
        thread.start();
    }

    private static void fetch() {
        try {
            HttpResponse<String> response = ApiBase.send(HTTP,
                    base -> HttpRequest.newBuilder(
                                    URI.create(base + "/api/cloud/configs?sort=popular&limit=40"))
                            .timeout(Duration.ofSeconds(12))
                            .header("User-Agent", "AppleClient/Cloud")
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IOException("HTTP " + response.statusCode());
            }
            JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
            List<Item> next = new ArrayList<>();
            if (root.has("items") && root.get("items").isJsonArray()) {
                for (JsonElement element : root.getAsJsonArray("items")) {
                    Item item = GSON.fromJson(element, Item.class);
                    if (item != null && item.id > 0 && item.title != null) {
                        next.add(item);
                    }
                }
            }
            ITEMS.clear();
            ITEMS.addAll(next);
            loaded = true;
            lastRefresh = System.currentTimeMillis();
        } catch (Throwable throwable) {
            error = "Не удалось загрузить облако";
        } finally {
            loading = false;
        }
    }

    public static void loadThumb(Item item) {
        if (item == null || item.imageTried) {
            return;
        }
        if (item.image == null || item.image.isBlank()) {
            item.imageTried = true;
            return;
        }
        item.imageTried = true;
        String url = item.image;
        Thread thread = new Thread(() -> {
            try {
                HttpResponse<byte[]> response = url.startsWith("http")
                        ? HTTP.send(HttpRequest.newBuilder(URI.create(url))
                                .timeout(Duration.ofSeconds(12))
                                .GET()
                                .build(), HttpResponse.BodyHandlers.ofByteArray())
                        : ApiBase.send(HTTP, base -> HttpRequest.newBuilder(URI.create(base + url))
                                .timeout(Duration.ofSeconds(12))
                                .GET()
                                .build(), HttpResponse.BodyHandlers.ofByteArray());
                if (response.statusCode() == 200 && response.body() != null && response.body().length < 6_000_000) {
                    item.imageBytes = response.body();
                }
            } catch (Throwable ignored) {
            }
        }, "AppleCloud-Thumb");
        thread.setDaemon(true);
        thread.start();
    }

    public static boolean takeGuiDirty() {
        boolean dirty = guiDirty;
        guiDirty = false;
        return dirty;
    }

    public static void installById(int id) {
        Thread thread = new Thread(() -> {
            try {
                HttpResponse<String> response = ApiBase.send(HTTP,
                        base -> HttpRequest.newBuilder(URI.create(base + "/api/cloud/configs/" + id))
                                .timeout(Duration.ofSeconds(12))
                                .header("User-Agent", "AppleClient/Cloud")
                                .GET()
                                .build(),
                        HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200) {
                    throw new IOException("HTTP " + response.statusCode());
                }
                Item item = GSON.fromJson(JsonParser.parseString(response.body()), Item.class);
                if (item == null || item.id <= 0) {
                    throw new IOException("bad item");
                }
                download(item);
            } catch (Throwable throwable) {
                message = "Не удалось скачать конфиг";
            }
        }, "AppleCloud-Link");
        thread.setDaemon(true);
        thread.start();
    }

    public static void tick() {
        String name = pendingLoad;
        if (name == null) {
            return;
        }
        pendingLoad = null;
        try {
            dev.wtfpolar.Client client = dev.wtfpolar.Client.get();
            ConfigManager manager = client == null ? null : client.configManager();
            if (manager == null) {
                return;
            }
            if (manager.load(name)) {
                guiDirty = true;
                dev.wtfpolar.utils.notification.NotificationManager.send(
                        "Конфиг \"" + name + "\" из облака применён",
                        dev.wtfpolar.utils.notification.NotificationManager.Type.INFO);
            }
        } catch (Throwable ignored) {
        }
    }

    public static boolean isInstalling(Item item) {
        return item != null && item.installing;
    }

    public static void install(Item item) {
        if (item == null || item.installing) {
            return;
        }
        item.installing = true;
        Thread thread = new Thread(() -> download(item), "AppleCloud-Install");
        thread.setDaemon(true);
        thread.start();
    }

    private static void download(Item item) {
        try {
            HttpResponse<byte[]> response = ApiBase.send(HTTP,
                    base -> HttpRequest.newBuilder(
                                    URI.create(base + "/api/cloud/configs/" + item.id + "/download"))
                            .timeout(Duration.ofSeconds(25))
                            .header("User-Agent", "AppleClient/Cloud")
                            .GET()
                            .build(),
                    HttpResponse.BodyHandlers.ofByteArray());
            if (response.statusCode() != 200 || response.body() == null || response.body().length == 0) {
                throw new IOException("HTTP " + response.statusCode());
            }
            Path dir = ConfigManager.directory();
            Files.createDirectories(dir);
            String base = sanitem(item.title);
            Path target = dir.resolve(base + ".json");
            int index = 2;
            while (Files.exists(target)) {
                target = dir.resolve(base + " (" + index++ + ").json");
            }
            Files.write(target, response.body());
            pendingLoad = target.getFileName().toString().replace(".json", "");
            guiDirty = true;
        } catch (Throwable throwable) {
            message = "Не удалось скачать конфиг";
        } finally {
            item.installing = false;
        }
    }

    private static String sanitem(String raw) {
        String name = raw == null ? "cloud config" : raw.replaceAll("[\\\\/:*?\"<>|]", "").trim();
        if (name.length() > 32) {
            name = name.substring(0, 32).trim();
        }
        return name.isEmpty() ? "cloud config" : name;
    }
}
