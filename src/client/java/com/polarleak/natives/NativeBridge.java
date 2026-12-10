
package com.polarleak.natives;

import com.polarleak.util.Ban;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class NativeBridge {

    private static final String RESOURCE = "/assets/polarleak/native/polarleak_x64.dll";
    private static volatile boolean loaded;

    private NativeBridge() {}

    public static synchronized void load() throws IOException {
        if (loaded) return;

        byte[] raw;
        try (InputStream is = NativeBridge.class.getResourceAsStream(RESOURCE)) {
            if (is == null) throw new IOException("native resource missing: " + RESOURCE);
            raw = is.readAllBytes();
        }

        String hex = sha256Hex(raw);
        String base = System.getenv("LOCALAPPDATA");
        if (base == null || base.isBlank()) base = System.getProperty("java.io.tmpdir");
        Path dir = Paths.get(base, "PolarLeak", "native");
        Files.createDirectories(dir);

        Path dll = dir.resolve("polarleak-" + hex + ".dll");
        if (!Files.exists(dll)) {
            Path tmp = dir.resolve(hex + "-" + ProcessHandle.current().pid() + ".tmp");
            Files.write(tmp, raw, StandardOpenOption.CREATE, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
            try {
                Files.move(tmp, dll, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException race) {
                Files.deleteIfExists(tmp);
                if (!Files.exists(dll)) throw race;
            }
        }

        System.load(dll.toAbsolutePath().toString());
        loaded = healthCheck();
        if (loaded) {
            try {
                bindBanHook(NativeBridge.class);
            } catch (Throwable ignored) {
            }
        }
    }

    private static boolean healthCheck() {
        try {
            if (!selfCheck()) return false;
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    public static boolean isLoaded() { return loaded; }

    public static native int    verifyEnv();
    public static native byte[] collectHwid();
    public static native byte[] selfScan();
    public static native void   shutdown();

    public static native boolean selfCheck();
    public static native byte[]  unseal(byte[] ct, byte[] tag, String className);
    public static native String  strDec(String blob);
    public static native boolean verifyDigest(byte[] data, String expectedHex);
    public static native boolean verifyPolicy(int envFlags);

    public static void banHook(String reason, String detail) {
        try {
            Ban.report(reason, detail);
        } catch (Throwable ignored) {
        }
    }

    public static native void bindBanHook(Class<?> hook);

    private static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] d = md.digest(data);
            StringBuilder sb = new StringBuilder(d.length * 2);
            for (byte b : d) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
