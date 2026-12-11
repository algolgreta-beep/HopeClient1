package dev.hope.guard;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;

/**
 * Загрузчик нативной защиты Hope.
 *
 * DLL не лежит в jar - качается с сайта и грузится в рантайме через {@link System#load}.
 * Так код защиты (проверка лицензии, RSA, HWID) не виден в jar и его сложнее вырезать.
 *
 * Пакет намеренно dev.hope.guard, а не dev.wtfpolar: обфускатор переименовывает только
 * dev.wtfpolar, а имена JNI-функций завязаны на пакет+класс - их переименовывать нельзя.
 */
public final class Guard {

    // адрес DLL на сайте - только HTTPS
    private static final String DLL_URL = "https://hopeclient.cyou/download/hopeguard.dll";

    // SHA-256 боевой hopeguard.dll в hex. Подставляется после сборки прод-DLL.
    // Скачанная DLL с другим хэшем не грузится (защита от подмены кэша/MITM).
    private static final String EXPECTED_SHA256 = "44d5533e3eb2def84d0974e3e4026353ee5333a9ee5337b0a1c5a6a843dd6062";

    private static volatile boolean loaded;

    private Guard() {}

    // ---- нативные методы (реализованы в hopeguard.dll)
    public static native String ping();                          // версия, проверка загрузки
    public static native String hwid();                          // отпечаток машины
    public static native byte[] unlock(String key, String hwid); // расшифрованный блоб или пусто

    /** Качает DLL (с проверкой хэша) и грузит её. true - успех. */
    public static synchronized boolean init() {
        if (loaded) return true;
        try {
            if (!DLL_URL.startsWith("https://")) return false; // только HTTPS
            Path dll = cacheDir().resolve("hopeguard-" + EXPECTED_SHA256.substring(0, 16) + ".dll");
            boolean ok = Files.exists(dll) && Files.size(dll) > 0 && hashMatches(dll);
            if (!ok) {
                download(DLL_URL, dll);
                if (!hashMatches(dll)) { Files.deleteIfExists(dll); return false; }
            }
            System.load(dll.toAbsolutePath().toString());
            loaded = ping() != null;
            return loaded;
        } catch (Throwable t) {
            return false;
        }
    }

    /**
     * Проверка лицензии. Возвращает грант из блоба или null.
     * Грант дальше используется клиентом (например, как ключ к зашифрованным ресурсам),
     * чтобы одной правкой байта защиту было не снять.
     */
    public static String unlockGrant(String key) {
        if (!loaded && !init()) return null;
        try {
            byte[] blob = unlock(key, hwid());
            if (blob == null || blob.length == 0) return null;
            String json = new String(blob, StandardCharsets.UTF_8);
            if (!"true".equals(jsonField(json, "ok"))) return null;
            long exp = parseLong(jsonField(json, "exp"));
            if (exp <= 0 || System.currentTimeMillis() > exp) return null;
            String grant = jsonField(json, "grant");
            return (grant == null || grant.isEmpty()) ? null : grant;
        } catch (Throwable t) {
            return null;
        }
    }

    /** Коротко: валидна ли лицензия. */
    public static boolean verify(String key) {
        return unlockGrant(key) != null;
    }

    private static boolean hashMatches(Path dll) {
        if (EXPECTED_SHA256 == null || EXPECTED_SHA256.length() != 64) return false; // хэш ещё не задан
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] h = md.digest(Files.readAllBytes(dll));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
            return sb.toString().equalsIgnoreCase(EXPECTED_SHA256);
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
        HttpClient client = HttpClient.newBuilder().connectTimeout(java.time.Duration.ofSeconds(10)).followRedirects(HttpClient.Redirect.NEVER).build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).timeout(java.time.Duration.ofSeconds(30)).GET().build();
        HttpResponse<byte[]> resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
        byte[] data = resp.body();
        if (data.length < 1024 || data.length > 16 * 1024 * 1024 || data[0] != 'M' || data[1] != 'Z')
            throw new IllegalStateException("Invalid native DLL response");
        Path temp = Files.createTempFile(dest.getParent(), "hope-native-", ".part");
        try {
            Files.write(temp, data);
            if (!hashMatches(temp)) throw new SecurityException("Native DLL hash mismatch");
            Files.move(temp, dest, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(temp); }
    }

    // ---- крошечный разбор плоского JSON ("field":"value" или "field":number)
    private static String jsonField(String json, String field) {
        String pat = "\"" + field + "\"";
        int p = json.indexOf(pat);
        if (p < 0) return null;
        p = json.indexOf(':', p + pat.length());
        if (p < 0) return null;
        p++;
        while (p < json.length() && Character.isWhitespace(json.charAt(p))) p++;
        if (p < json.length() && json.charAt(p) == '"') {
            int e = json.indexOf('"', ++p);
            return e < 0 ? null : json.substring(p, e);
        }
        int e = p;
        while (e < json.length() && ",}".indexOf(json.charAt(e)) < 0) e++;
        return json.substring(p, e).trim();
    }

    private static long parseLong(String s) {
        try { return s == null ? 0 : Long.parseLong(s.trim()); } catch (Exception e) { return 0; }
    }
}
