package dev.wtfpolar.media;

import dev.wtfpolar.utils.math.ChatUtils;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

public final class YtDlp {
    private static final File EXE = new File("Apple" + File.separator + "media" + File.separator + "yt-dlp.exe");
    private static final String[] DOWNLOAD_URLS = {
            "https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe",
            "https://gh-proxy.com/https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe",
            "https://ghfast.top/https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe",
            "https://github.moeyy.xyz/https://github.com/yt-dlp/yt-dlp/releases/latest/download/yt-dlp.exe"
    };
    private static volatile boolean busy = false;

    private YtDlp() {
    }

    public static boolean isBusy() {
        return busy;
    }

    public static void resolve(String url, Consumer<String> onReady, Consumer<String> onFail) {
        if (busy) {
            onFail.accept("Предыдущее видео ещё загружается, подожди пару секунд.");
            return;
        }
        busy = true;
        Thread t = new Thread(() -> {
            try {
                if (!ensureExe()) {
                    onFail.accept("Не удалось скачать yt-dlp.exe — проверь интернет.");
                    return;
                }
                ChatUtils.addChatMessage("§e[Экран] §7Получаю видео с YouTube...");
                ProcessBuilder pb = new ProcessBuilder(
                        EXE.getAbsolutePath(), "--no-playlist", "--no-warnings",
                        "-f", "22/18/best[height<=720][ext=mp4]/b[height<=720]",
                        "-g", url);
                pb.redirectErrorStream(false);
                Process p = pb.start();
                String directUrl = null;
                StringBuilder err = new StringBuilder();
                Thread errThread = new Thread(() -> {
                    try (InputStream es = p.getErrorStream()) {
                        byte[] buf = new byte[4096];
                        int n;
                        while ((n = es.read(buf)) > 0) {
                            synchronized (err) {
                                if (err.length() < 4000) err.append(new String(buf, 0, n, StandardCharsets.UTF_8));
                            }
                        }
                    } catch (Exception ignored) {
                    }
                });
                errThread.setDaemon(true);
                errThread.start();
                try (InputStream is = p.getInputStream()) {
                    java.io.BufferedReader reader = new java.io.BufferedReader(new java.io.InputStreamReader(is, StandardCharsets.UTF_8));
                    String line;
                    while ((line = reader.readLine()) != null) {
                        line = line.trim();
                        if (line.startsWith("http")) {
                            directUrl = line;
                        }
                    }
                }
                if (!p.waitFor(45, TimeUnit.SECONDS)) {
                    p.destroyForcibly();
                    onFail.accept("YouTube не ответил за 45 секунд.");
                    return;
                }
                if (directUrl == null || directUrl.isEmpty()) {
                    String e = "";
                    synchronized (err) {
                        e = err.toString();
                    }
                    if (e.contains("Private video") || e.contains("Sign in")) {
                        onFail.accept("Видео приватное или требует входа — такое не показать.");
                    } else if (e.contains("is not a valid URL") || e.toLowerCase().contains("unable to download")) {
                        onFail.accept("Не понял ссылку. Нужна полная ссылка вида https://www.youtube.com/watch?v=...");
                    } else {
                        onFail.accept("Не удалось получить видео (недоступно или YouTube поменял формат).");
                    }
                    return;
                }
                onReady.accept(directUrl);
            } catch (Exception e) {
                onFail.accept("Ошибка получения видео: " + e.getMessage());
            } finally {
                busy = false;
            }
        }, "Apple-YtDlp");
        t.setDaemon(true);
        t.start();
    }

    private static boolean ensureExe() {
        if (EXE.exists() && EXE.length() > 1_000_000L) {
            return true;
        }
        Exception lastError = null;
        for (int attempt = 0; attempt < DOWNLOAD_URLS.length; attempt++) {
            try {
                if (!attemptFirstUrl(DOWNLOAD_URLS[attempt])) {
                    continue;
                }
                return true;
            } catch (Exception e) {
                lastError = e;
                System.err.println("[Apple-Media] Зеркало " + (attempt + 1) + " не сработало: " + e);
            }
        }
        if (lastError != null) {
            System.err.println("[Apple-Media] yt-dlp скачать не удалось. Скачай вручную с https://github.com/yt-dlp/yt-dlp/releases и положи в Nightix/media/yt-dlp.exe");
        }
        return false;
    }

    private static boolean attemptFirstUrl(String urlStr) throws Exception {
        EXE.getParentFile().mkdirs();
        File tmp = new File(EXE.getParentFile(), "yt-dlp.exe.part");
        HttpURLConnection conn = (HttpURLConnection) new URL(urlStr).openConnection();
        conn.setRequestProperty("User-Agent", "Mozilla/5.0");
        conn.setInstanceFollowRedirects(true);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(30000);
        int code = conn.getResponseCode();
        if (code != 200) {
            System.err.println("[Apple-Media] HTTP " + code + " от " + urlStr);
            return false;
        }
        long total = conn.getContentLengthLong();
        try (InputStream in = conn.getInputStream();
             FileOutputStream out = new FileOutputStream(tmp)) {
            byte[] buf = new byte[65536];
            long done = 0;
            int n;
            long lastMsg = 0;
            while ((n = in.read(buf)) > 0) {
                out.write(buf, 0, n);
                done += n;
                long now = System.currentTimeMillis();
                if (total > 0 && now - lastMsg > 4000) {
                    lastMsg = now;
                    ChatUtils.addChatMessage("§e[Экран] §7Скачиваю yt-dlp... "
                            + (done / 1_000_000L) + "§7/§a" + (total / 1_000_000L) + " МБ");
                }
            }
        }
        if (tmp.length() < 1_000_000L) {
            tmp.delete();
            return false;
        }
        if (EXE.exists()) EXE.delete();
        return tmp.renameTo(EXE);
    }
}
