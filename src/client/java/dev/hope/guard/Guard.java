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

public final class Guard {

    private static final String DLL_URL = "https://hope.example/download/hopeguard.dll";

    private static final String EXPECTED_SHA256 = "c60bc98d609d12438ff2490282f88feed02645015ab13c1eeeaf86aad048b54e";

    private static volatile boolean loaded;

    private Guard() {}

    public static native String ping();
    public static native String hwid();
    public static native byte[] unlock(String key, String hwid);

    public static synchronized boolean init() {
        if (loaded) return true;
        try {
            if (!DLL_URL.startsWith("https://")) return false;
            Path dll = cacheDir().resolve("hopeguard.dll");
            boolean ok = Files.exists(dll) && Files.size(dll) > 0 && hashMatches(dll);
            if (!ok) {
                download(DLL_URL, dll);
                if (!hashMatches(dll)) { Files.deleteIfExists(dll); return false; }
            }
            System.load(dll.toAbsolutePath().toString());
            loaded = true;
            return ping() != null;
        } catch (Throwable t) {
            return false;
        }
    }

    public static String unlockGrant(String key) {
        if (!loaded && !init()) return null;
        try {
            byte[] blob = unlock(key, hwid());
            if (blob == null || blob.length == 0) return null;
            String json = new String(blob, StandardCharsets.UTF_8);
            if (!"true".equals(jsonField(json, "ok"))) return null;
            long exp = parseLong(jsonField(json, "exp"));
            if (exp > 0 && System.currentTimeMillis() > exp) return null;
            String grant = jsonField(json, "grant");
            return (grant == null || grant.isEmpty()) ? null : grant;
        } catch (Throwable t) {
            return null;
        }
    }

    public static boolean verify(String key) {
        return unlockGrant(key) != null;
    }

    private static boolean hashMatches(Path dll) {
        if (EXPECTED_SHA256 == null || EXPECTED_SHA256.isEmpty()) return true;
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
        HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NEVER).build();
        HttpRequest req = HttpRequest.newBuilder(URI.create(url)).GET().build();
        HttpResponse<byte[]> resp = client.send(req, HttpResponse.BodyHandlers.ofByteArray());
        if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
        Files.write(dest, resp.body());
    }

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
