package dev.hope.guard;

import net.fabricmc.loader.api.FabricLoader;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;

/**
 * Лицензионный гейт клиента (наша защита, не связана со старым AppleGuard).
 *
 * Поток:
 *   1. берём ключ пользователя из файла (config/hope-key.txt в папке игры или ~/.hope/key.txt);
 *   2. через нативную {@link Guard} спрашиваем сервер, получаем расшифрованный grant;
 *   3. из grant выводим ключ (SHA-256) - его можно использовать для расшифровки защищённых
 *      ресурсов клиента, чтобы снять защиту одной правкой проверки было нельзя.
 *
 * ENFORCE держим выключенным, пока в hopeguard.dll и Guard не вписаны реальные адреса сервера
 * и DLL ещё не залита на сайт. После деплоя поставить ENFORCE = true и пересобрать.
 */
public final class License {

    /** true - без валидной лицензии клиент не стартует. Включить после деплоя сервера. */
    public static final boolean ENFORCE = false;

    private static volatile boolean checked;
    private static volatile boolean licensed;
    private static volatile String grant;

    private License() {}

    /** Главная проверка. true - можно запускать клиент. */
    public static synchronized boolean check() {
        if (checked) return licensed;
        checked = true;
        try {
            if (FabricLoader.getInstance().isDevelopmentEnvironment()) { licensed = true; return true; }
            String key = readKey();
            if (key == null || key.isEmpty()) { licensed = false; return false; }
            String g = Guard.unlockGrant(key);
            if (g == null) { licensed = false; return false; }
            grant = g;
            licensed = true;
            return true;
        } catch (Throwable t) {
            licensed = false;
            return false;
        }
    }

    public static boolean isLicensed() { return checked ? licensed : check(); }

    /** grant с сервера (после успешной проверки), иначе null. */
    public static String grant() { return grant; }

    /** Ключ для расшифровки защищённых ресурсов: SHA-256(grant). null, если не лицензирован. */
    public static byte[] resourceKey() {
        if (grant == null) return null;
        try {
            return MessageDigest.getInstance("SHA-256").digest(grant.getBytes(StandardCharsets.UTF_8));
        } catch (Throwable t) {
            return null;
        }
    }

    private static String readKey() {
        for (Path p : keyPaths()) {
            try {
                if (Files.exists(p)) {
                    String s = Files.readString(p, StandardCharsets.UTF_8).trim();
                    if (!s.isEmpty()) return s;
                }
            } catch (Throwable ignored) {}
        }
        return null;
    }

    private static Path[] keyPaths() {
        Path game;
        try { game = FabricLoader.getInstance().getGameDir(); }
        catch (Throwable t) { game = Path.of("."); }
        return new Path[] {
            game.resolve("config").resolve("hope-key.txt"),
            Path.of(System.getProperty("user.home"), ".hope", "key.txt"),
        };
    }
}
