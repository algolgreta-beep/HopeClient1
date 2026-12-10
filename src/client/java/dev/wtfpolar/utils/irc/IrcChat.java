package dev.wtfpolar.utils.irc;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import dev.wtfpolar.cosmetic.AccountLink;
import dev.wtfpolar.cosmetic.SiteCosmetics;
import dev.wtfpolar.utils.math.ChatUtils;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.List;
import java.util.Queue;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentLinkedQueue;

public final class IrcChat {

    public static final List<String> ALL_PREFIXES = List.of(
            "admin", "burmalda", "dangerous", "devstvenik", "drun",
            "qcold", "shade", "staff", "vozduxan", "win", "youtuber"
    );

    private static final Path PREFIX_FILE = Path.of("C:\\AppleDlc", "irc_prefix.txt");

    private static volatile IrcChat instance;

    public static IrcChat get() {
        if (instance == null) instance = new IrcChat();
        return instance;
    }

    private volatile boolean enabled = false;
    private volatile String prefix = loadPrefix();
    private volatile boolean connecting = false;
    private WebSocket ws;

    private final Queue<String> pending = new ConcurrentLinkedQueue<>();

    private volatile String lastSentText = "";
    private volatile long lastSentAt = 0;

    private IrcChat() {
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getPrefix() {
        return prefix;
    }

    public void setPrefix(String p) {
        prefix = p == null ? "" : p.trim().toLowerCase();
        savePrefix(prefix);
    }

    public void setEnabled(boolean on) {
        if (on == enabled) return;
        enabled = on;
        if (on) connect();
        else close();
    }

    public void send(String text) {
        if (!enabled) return;
        String t = text == null ? "" : text.trim();
        if (t.isEmpty()) return;

        String out = prefix.isEmpty() ? t : "[" + prefix + "] " + t;

        String self = AccountLink.username;
        if (self.isEmpty()) {
            self = MinecraftClient.getInstance().getSession() == null
                    ? "player" : MinecraftClient.getInstance().getSession().getUsername();
            self = AccountLink.displayName(self);
        }
        showMessage(self, prefix, t);

        if (ws == null) {
            pending.offer(out);
            connect();
            return;
        }
        sendRaw(out);
    }

    private void sendRaw(String out) {
        lastSentText = out;
        lastSentAt = System.currentTimeMillis();
        JsonObject msg = new JsonObject();
        msg.addProperty("type", "message");
        msg.addProperty("text", out);
        ws.sendText(msg.toString(), true);
    }

    private void connect() {
        if (connecting || ws != null) return;
        String token = AccountLink.token();
        String hwid = AccountLink.identityHwid();
        if (token.isEmpty() && hwid.isEmpty()) {
            ChatUtils.addChatMessage("§cIRC: нет ни токена, ни HWID — сначала войди через лаунчер");
            enabled = false;
            return;
        }
        String query = token.isEmpty() ? "?hwid=" + hwid : "?token=" + token;
        connecting = true;
        String url = SiteCosmetics.API.replace("https://", "wss://").replace("http://", "ws://")
                + "/api/chat/ws" + query;
        HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(10))
                .build()
                .newWebSocketBuilder()
                .buildAsync(URI.create(url), new Listener())
                .whenComplete((w, ex) -> {
                    connecting = false;
                    if (ex != null) {
                        enabled = false;
                        ChatUtils.addChatMessage("§cIRC: не подключился (" + ex.getMessage() + ")");
                    }
                });
    }

    private void close() {
        if (ws != null) {
            try { ws.sendClose(WebSocket.NORMAL_CLOSURE, "bye"); } catch (Exception ignored) {}
            ws = null;
        }
    }

    private void showMessage(String name, String pfx, String text) {
        MinecraftClient mc = MinecraftClient.getInstance();

        mc.execute(() -> {
            if (mc.inGameHud == null || mc.inGameHud.getChatHud() == null) return;

            MutableText line = Text.literal("§d[IRC] ");
            int puaIdx = pfx == null ? -1 : ALL_PREFIXES.indexOf(pfx);
            if (puaIdx >= 0) {

                line.append(Text.literal(String.valueOf((char) (0xE000 + puaIdx)) + " ")
                        .styled(s -> s.withFont(new net.minecraft.text.StyleSpriteSource.Font(Identifier.of("client", "prefixes")))));
            }
            line.append(Text.literal("§f" + name + " §7» §f" + text));
            mc.inGameHud.getChatHud().addMessage(line);
        });
    }

    private static String[] splitPrefix(String text) {
        if (text != null && text.length() > 2 && text.charAt(0) == '[') {
            int end = text.indexOf(']');
            if (end > 1 && end < 24) {
                String p = text.substring(1, end).toLowerCase();
                if (ALL_PREFIXES.contains(p)) {
                    return new String[]{p, text.substring(end + 1).trim()};
                }
            }
        }
        return new String[]{"", text == null ? "" : text};
    }

    private static String loadPrefix() {
        try {
            if (Files.exists(PREFIX_FILE)) {
                String p = Files.readString(PREFIX_FILE).trim().toLowerCase();
                if (ALL_PREFIXES.contains(p)) return p;
            }
        } catch (Exception ignored) {
        }
        return "";
    }

    private static void savePrefix(String p) {
        try {
            Files.createDirectories(PREFIX_FILE.getParent());
            Files.writeString(PREFIX_FILE, p);
        } catch (Exception ignored) {
        }
    }

    private final class Listener implements WebSocket.Listener {
        @Override
        public void onOpen(WebSocket webSocket) {
            ws = webSocket;
            ChatUtils.addChatMessage("§aIRC: подключено. Пишешь с .irc <текст>");
            String p;
            while ((p = pending.poll()) != null) sendRaw(p);
            WebSocket.Listener.super.onOpen(webSocket);
        }

        @Override
        public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
            try {
                JsonObject j = JsonParser.parseString(data.toString()).getAsJsonObject();
                String ev = j.has("event") ? j.get("event").getAsString() : "";
                if ("message".equals(ev) && j.has("message")) {
                    JsonObject m = j.getAsJsonObject("message");
                    JsonObject u = m.has("user") && m.get("user").isJsonObject() ? m.getAsJsonObject("user") : null;
                    String name = u != null && u.has("name") ? u.get("name").getAsString() : "site";
                    String raw = m.has("text") ? m.get("text").getAsString() : "";

                    boolean ownEcho = name.equalsIgnoreCase(AccountLink.username)
                            && raw.equals(lastSentText)
                            && System.currentTimeMillis() - lastSentAt < 3000;
                    if (ownEcho) {
                        webSocket.request(1);
                        return WebSocket.Listener.super.onText(webSocket, data, last);
                    }

                    String[] split = splitPrefix(raw);
                    showMessage(name, split[0], split[1]);
                } else if ("history".equals(ev) && j.has("messages")) {

                    var arr = j.getAsJsonArray("messages");
                    int from = Math.max(0, arr.size() - 10);
                    for (int i = from; i < arr.size(); i++) {
                        JsonObject m = arr.get(i).getAsJsonObject();
                        JsonObject u = m.has("user") && m.get("user").isJsonObject() ? m.getAsJsonObject("user") : null;
                        String name = u != null && u.has("name") ? u.get("name").getAsString() : "site";
                        String raw = m.has("text") ? m.get("text").getAsString() : "";
                        String[] split = splitPrefix(raw);
                        showMessage(name, split[0], split[1]);
                    }
                } else if ("error".equals(ev)) {
                    ChatUtils.addChatMessage("§cIRC: " + (j.has("message") ? j.get("message").getAsString() : "ошибка"));
                }
            } catch (Exception ignored) {
            }
            webSocket.request(1);
            return WebSocket.Listener.super.onText(webSocket, data, last);
        }

        @Override
        public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
            if (enabled) {
                ChatUtils.addChatMessage("§7IRC: отключено (" + statusCode + ")");
                enabled = false;
            }
            ws = null;
            return WebSocket.Listener.super.onClose(webSocket, statusCode, reason);
        }

        @Override
        public void onError(WebSocket webSocket, Throwable error) {
            if (enabled) {
                ChatUtils.addChatMessage("§cIRC: сеть упала");
                enabled = false;
            }
            ws = null;
        }
    }

    public String prefixIcon() {
        return prefix;
    }
}
