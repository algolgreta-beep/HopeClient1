package dev.hope.guard;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

/**
 * Загрузчик нативной защиты Hope.
 *
 * DLL не лежит в jar — качается с сайта и грузится в рантайме через {@link System#load}.
 * Так код защиты (проверка лицензии, RSA, HWID) не виден в jar и его сложнее вырезать.
 *
 * Пакет намеренно dev.hope.guard, а не dev.wtfpolar: обфускатор переименовывает только
 * dev.wtfpolar, а имена JNI-функций завязаны на пакет+класс — их переименовывать нельзя.
 */
public final class Guard {

    // адрес DLL на сайте (меняется при деплое)
    private static final String DLL_URL = "https://hope.example/download/hopeguard.dll";

    private static volatile boolean loaded;

    private Guard() {}

    // ---- нативные методы (реализованы в hopeguard.dll)
    public static native String ping();                        // версия, проверка загрузки
    public static native String hwid();                        // отпечаток машины
    public static native byte[] unlock(String key, String hwid); // токен при валидной лицензии, иначе пусто

    /** Качает DLL (если нужно) и грузит её. true — успех. */
    public static synchronized boolean init(String key) {
        if (loaded) return true;
        try {
            Path dll = cacheDir().resolve("hopeguard.dll");
            if (!Files.exists(dll) || Files.size(dll) == 0) download(DLL_URL, dll);
            System.load(dll.toAbsolutePath().toString());
            loaded = true;
            return ping() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    /** Проверка лицензии: true — ключ валиден для этой машины. */
    public static boolean verify(String key) {
        if (!loaded && !init(key)) return false;
        try {
            byte[] token = unlock(key, hwid());
            return token != null && token.length > 0;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Path cacheDir() throws Exception {
        Path dir = Path.of(System.getProperty("user.home"), ".hope");
        Files.createDirectories(dir);
        return dir;
    }

    private static void download(String url, Path dest) throws Exception {
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<InputStream> resp = client.send(req, HttpResponse.BodyHandlers.ofInputStream());
        if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
        try (InputStream in = resp.body()) {
            Files.copy(in, dest, StandardCopyOption.REPLACE_EXISTING);
        }
    }
}
