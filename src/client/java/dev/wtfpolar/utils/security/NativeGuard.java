package dev.wtfpolar.utils.security;

import net.fabricmc.loader.api.FabricLoader;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class NativeGuard {

    private static volatile boolean loaded = false;
    private static volatile boolean attempted = false;

    private NativeGuard() {}

    public static boolean isLoaded() {
        ensureLoaded();
        return loaded;
    }

    public static synchronized void ensureLoaded() {
        if (attempted) return;
        attempted = true;
        if (FabricLoader.getInstance().isDevelopmentEnvironment()) return;
        try {
            Path dir = Path.of("C:\\AppleDlc", "natives");
            Files.createDirectories(dir);
            Path dll = dir.resolve("appleguard.dll");

            try (InputStream in = NativeGuard.class.getResourceAsStream("/natives/appleguard.dll")) {
                if (in == null) {
                    System.out.println("[AppleGuard] natives/appleguard.dll не найден в ресурсах, защита выключена");
                    return;
                }
                Files.copy(in, dll, StandardCopyOption.REPLACE_EXISTING);
            }
            System.load(dll.toAbsolutePath().toString());
            loaded = true;
        } catch (Throwable t) {
            System.out.println("[AppleGuard] не удалось загрузить нативку: " + t);
        }
    }

    public static String hwid() {
        if (!isLoaded()) return "";
        try {
            String h = nHwid();
            return h == null ? "" : h;
        } catch (Throwable t) {
            return "";
        }
    }

    public static boolean antiDebug() {
        if (!isLoaded()) return false;
        try { return nAntiDebug(); } catch (Throwable t) { return false; }
    }

    public static boolean isVM() {
        if (!isLoaded()) return false;
        try { return nIsVM(); } catch (Throwable t) { return false; }
    }

    public static byte[] xtea(byte[] data, boolean decrypt) {
        if (!isLoaded()) return data;
        try {
            byte[] r = nXtea(data, decrypt);
            return r == null ? data : r;
        } catch (Throwable t) {
            return data;
        }
    }

    public static long integrity() {
        if (!isLoaded()) return 0;
        try { return nIntegrity(); } catch (Throwable t) { return 0; }
    }

    private static native String nHwid();
    private static native boolean nAntiDebug();
    private static native boolean nIsVM();
    private static native byte[] nXtea(byte[] data, boolean decrypt);
    private static native long nIntegrity();
}
