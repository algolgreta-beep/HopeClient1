package dev.wtfpolar.alt;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.util.Identifier;
import dev.wtfpolar.utils.notification.NotificationManager;

import javax.swing.JDialog;
import javax.swing.JFileChooser;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.Frame;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public final class SkinManager {

    private static final Path DIR = Path.of("C:/AppleDlc/Apple/skins");
    private static final Map<String, Custom> CACHE = new ConcurrentHashMap<>();
    private static final Set<String> LOADING = ConcurrentHashMap.newKeySet();
    private static final Set<String> CHECKED = ConcurrentHashMap.newKeySet();

    public record Custom(Identifier skin, Identifier cape, PlayerSkinType model) {}

    private SkinManager() {}

    public static Custom get(String account) {
        String key = key(account);
        if (key.isEmpty()) return null;
        Custom cached = CACHE.get(key);
        if (cached != null) return cached;
        if (CHECKED.contains(key) || !LOADING.add(key)) return null;
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) {
            LOADING.remove(key);
            return null;
        }
        mc.execute(() -> {
            try {
                load(key);
            } finally {
                CHECKED.add(key);
                LOADING.remove(key);
            }
        });
        return null;
    }

    public static boolean hasCustom(String account) {
        String key = key(account);
        if (key.isEmpty()) return false;
        return CACHE.containsKey(key) || Files.exists(skinFile(key)) || Files.exists(capeFile(key));
    }

    public static boolean hasSkin(String account) {
        String key = key(account);
        if (key.isEmpty()) return false;
        Custom custom = CACHE.get(key);
        return (custom != null && custom.skin() != null) || Files.exists(skinFile(key));
    }

    public static boolean hasCape(String account) {
        String key = key(account);
        if (key.isEmpty()) return false;
        Custom custom = CACHE.get(key);
        return (custom != null && custom.cape() != null) || Files.exists(capeFile(key));
    }

    public static void applySkinFile(Path file) {
        String key = currentKey();
        if (key.isEmpty() || file == null) return;
        Thread thread = new Thread(() -> {
            if (!validImage(file)) {
                notify("Скин должен быть PNG 64x64 или 64x32");
                return;
            }
            apply(key, file, modelFromName(file), true);
        }, "AppleClient-SkinApply");
        thread.setDaemon(true);
        thread.start();
    }

    public static void applyCapeFile(Path file) {
        String key = currentKey();
        if (key.isEmpty() || file == null) return;
        Thread thread = new Thread(() -> {
            if (!validImage(file)) {
                notify("Плащ должен быть PNG 64x32 или 64x64");
                return;
            }
            apply(key, file, null, false);
        }, "AppleClient-CapeApply");
        thread.setDaemon(true);
        thread.start();
    }

    private static void apply(String key, Path file, PlayerSkinType model, boolean skin) {
        try {
            Files.createDirectories(DIR);
            Files.copy(file, skin ? skinFile(key) : capeFile(key), StandardCopyOption.REPLACE_EXISTING);
            if (skin) Files.writeString(modelFile(key), model == PlayerSkinType.SLIM ? "slim" : "wide");
            CHECKED.remove(key);
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc == null) return;
            mc.execute(() -> {
                CACHE.remove(key);
                load(key);
                CHECKED.add(key);
                notify(skin ? "Скин применён: " + key : "Плащ применён: " + key);
            });
        } catch (Exception e) {
            notify("Не удалось применить " + (skin ? "скин" : "плащ"));
        }
    }

    private static void load(String key) {
        try {
            byte[] skinBytes = Files.exists(skinFile(key)) ? Files.readAllBytes(skinFile(key)) : null;
            byte[] capeBytes = Files.exists(capeFile(key)) ? Files.readAllBytes(capeFile(key)) : null;
            Identifier skin = skinBytes == null ? null : register(key + "_skin", skinBytes);
            Identifier cape = capeBytes == null ? null : register(key + "_cape", capeBytes);
            if (skin != null || cape != null) CACHE.put(key, new Custom(skin, cape, readModel(key)));
        } catch (Exception ignored) {
        }
    }

    private static Identifier register(String path, byte[] bytes) throws Exception {
        Identifier id = Identifier.of("appleclient", "custom_skin/" + path);
        NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
        MinecraftClient.getInstance().getTextureManager()
                .registerTexture(id, new NativeImageBackedTexture(id::toString, image));
        return id;
    }

    private static boolean validImage(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            NativeImage image = NativeImage.read(in);
            int width = image.getWidth();
            int height = image.getHeight();
            image.close();
            return width == 64 && (height == 64 || height == 32);
        } catch (Exception e) {
            return false;
        }
    }

    private static PlayerSkinType modelFromName(Path file) {
        String name = file.getFileName().toString().toLowerCase(Locale.ROOT);
        return name.matches(".*(slim|тонк).*") ? PlayerSkinType.SLIM : PlayerSkinType.WIDE;
    }

    public static Path downloadsFolder() {
        Path home = Path.of(System.getProperty("user.home", "."));
        for (String name : new String[]{"Downloads", "OneDrive/Downloads", "Загрузки"}) {
            Path path = home.resolve(name);
            if (Files.isDirectory(path)) return path;
        }
        return home;
    }

    private static String currentKey() {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null || mc.getSession() == null) return "";
        return key(mc.getSession().getUsername());
    }

    private static String key(String account) {
        if (account == null) return "";
        String key = account.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]", "_");
        return key.isBlank() ? "" : key;
    }

    private static Path skinFile(String key) {
        return DIR.resolve(key + "_skin.png");
    }

    private static Path capeFile(String key) {
        return DIR.resolve(key + "_cape.png");
    }

    private static Path modelFile(String key) {
        return DIR.resolve(key + "_model.txt");
    }

    private static PlayerSkinType readModel(String key) {
        try {
            return Files.exists(modelFile(key)) && "slim".equalsIgnoreCase(Files.readString(modelFile(key)).trim())
                    ? PlayerSkinType.SLIM : PlayerSkinType.WIDE;
        } catch (Exception e) {
            return PlayerSkinType.WIDE;
        }
    }

    private static void notify(String text) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (mc == null) return;
        mc.execute(() -> NotificationManager.send(text, NotificationManager.Type.INFO, 4000));
    }
}
