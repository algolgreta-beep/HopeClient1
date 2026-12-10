package dev.wtfpolar.utils.voice;

import com.google.gson.JsonParser;
import javax.sound.sampled.*;
import java.net.URI;
import java.net.http.*;
import java.nio.ByteBuffer;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;

public final class VoiceChat {
    public static final String DEFAULT_DEVICE = "По умолчанию";
    private static final AudioFormat FORMAT = new AudioFormat(16000, 16, 1, true, false);
    private static final int FRAME = 640;
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final VoiceChat INSTANCE = new VoiceChat();
    public static VoiceChat get() { return INSTANCE; }
    private volatile Session session;
    private volatile String status = "Выключен";
    private long nextConnect;
    public record Config(String endpoint, String token, String microphone, String output) {}
    private record Device(String label, Mixer.Info mixer) {}

    private static List<Device> devices(boolean microphone) {
        List<Device> result = new ArrayList<>();
        result.add(new Device(DEFAULT_DEVICE, null));
        Class<? extends DataLine> type = microphone ? TargetDataLine.class : SourceDataLine.class;
        Mixer.Info[] infos = AudioSystem.getMixerInfo();
        for (int i = 0; i < infos.length; i++) {
            try {
                if (AudioSystem.getMixer(infos[i]).isLineSupported(new DataLine.Info(type, FORMAT)))
                    result.add(new Device((i + 1) + " · " + infos[i].getName(), infos[i]));
            } catch (Exception ignored) {}
        }
        return result;
    }
    public static String[] deviceNames(boolean microphone) {
        return devices(microphone).stream().map(Device::label).toArray(String[]::new);
    }
    private static DataLine line(String choice, boolean microphone) throws LineUnavailableException {
        Class<? extends DataLine> type = microphone ? TargetDataLine.class : SourceDataLine.class;
        DataLine.Info info = new DataLine.Info(type, FORMAT);
        if (DEFAULT_DEVICE.equals(choice)) return (DataLine) AudioSystem.getLine(info);
        for (Device device : devices(microphone))
            if (device.label.equals(choice) && device.mixer != null)
                return (DataLine) AudioSystem.getMixer(device.mixer).getLine(info);
        throw new LineUnavailableException("Выбранное устройство отключено");
    }

    public synchronized void update(Config config, boolean enabled, boolean pushToTalk, float volume) {
        if (!enabled) { stop(); return; }
        if (session != null && !session.config.equals(config)) { stop(); nextConnect = 0; }
        if (session != null && session.closed) { session = null; nextConnect = System.currentTimeMillis() + 5000; }
        if (config.token == null || config.token.isBlank()) {
            status = "Нужен вход в аккаунт через лаунчер";
            return;
        }
        if (session == null && System.currentTimeMillis() >= nextConnect) {
            status = "Подключение…";
            Session fresh = new Session(config);
            session = fresh;
            fresh.connect();
        }
        if (session != null) {
            session.pushToTalk = pushToTalk;
            session.volume = Math.clamp(volume, 0F, 1F);
        }
    }
    public synchronized void stop() {
        Session current = session;
        session = null;
        if (current != null) current.close();
        status = "Выключен";
    }
    public String status() {
        Session current = session;
        if (current != null && current.ready && !current.closed)
            return current.pushToTalk ? "Микрофон включён" : "Голосовой чат подключён";
        return status;
    }
    public List<String> speakers() {
        Session current = session;
        if (current == null) return List.of();
        long now = System.currentTimeMillis();
        return current.peers.values().stream().filter(p -> now - p.lastAudio < 350)
                .map(p -> p.name).limit(4).toList();
    }
    private void fail(Session current, String message) {
        if (session == current) status = message;
        current.close();
    }
    private static final class Peer {
        final String name;
        final ArrayBlockingQueue<byte[]> frames = new ArrayBlockingQueue<>(5);
        volatile long lastAudio;
        Peer(String name) { this.name = name; }
    }
    private final class Session implements WebSocket.Listener {
        final Config config;
        final Map<Integer, Peer> peers = new ConcurrentHashMap<>();
        final AtomicBoolean sending = new AtomicBoolean();
        final StringBuilder text = new StringBuilder();
        final java.io.ByteArrayOutputStream binary = new java.io.ByteArrayOutputStream();
        volatile boolean closed, ready, pushToTalk;
        volatile float volume = 1;
        volatile WebSocket ws;
        volatile TargetDataLine microphone;
        volatile SourceDataLine output;
        Session(Config config) { this.config = config; }
        void connect() {
            try {
                HTTP.newWebSocketBuilder().connectTimeout(Duration.ofSeconds(8))
                        .header("Authorization", "Bearer " + config.token)
                        .buildAsync(URI.create(config.endpoint), this)
                        .whenComplete((socket, error) -> {
                            if (error != null && !closed) fail(this, "Голос: нет соединения или вход не подтверждён");
                            if (socket != null && closed) socket.abort();
                        });
            } catch (Exception e) { fail(this, "Голос: неверный адрес сервера"); }
        }
        void worker(String name, Runnable work) {
            Thread thread = new Thread(work, "Apple-Voice-" + name);
            thread.setDaemon(true);
            thread.start();
        }
        @Override public void onOpen(WebSocket socket) {
            ws = socket;
            if (closed) { socket.abort(); return; }
            socket.request(1);
            worker("Audio", () -> {
                try {
                    TargetDataLine input = (TargetDataLine) line(config.microphone, true);
                    synchronized (this) {
                        if (closed) { input.close(); return; }
                        microphone = input;
                        input.open(FORMAT, FRAME * 4);
                        input.start();
                    }
                    SourceDataLine speaker = (SourceDataLine) line(config.output, false);
                    synchronized (this) {
                        if (closed) { speaker.close(); return; }
                        output = speaker;
                        speaker.open(FORMAT, FRAME * 4);
                        speaker.start();
                        ready = true;
                    }
                    worker("Playback", this::playback);
                    capture();
                } catch (Exception e) {
                    if (!closed) fail(this, "Голос: проверь микрофон, устройство вывода и доступ Windows");
                }
            });
        }
        void capture() {
            byte[] frame = new byte[FRAME];
            while (!closed) {
                boolean heldAtStart = pushToTalk;
                int offset = 0;
                while (!closed && offset < FRAME) {
                    int read = microphone.read(frame, offset, FRAME - offset);
                    if (read <= 0) break;
                    offset += read;
                }
                if (closed) return;
                if (offset == FRAME && heldAtStart && pushToTalk && sending.compareAndSet(false, true)) {
                    ws.sendBinary(ByteBuffer.wrap(frame.clone()), true).whenComplete((ignored, error) -> {
                        sending.set(false);
                        if (error != null && !closed) fail(this, "Голос: соединение потеряно");
                    });
                }
            }
        }
        void playback() {
            try {
                while (!closed) {
                    int[] mix = new int[FRAME / 2];
                    for (Peer peer : peers.values()) {
                        byte[] frame = peer.frames.poll();
                        if (frame == null) continue;
                        for (int i = 0; i < mix.length; i++)
                            mix[i] += (short) ((frame[i * 2] & 255) | (frame[i * 2 + 1] << 8));
                    }
                    byte[] audio = new byte[FRAME];
                    for (int i = 0; i < mix.length; i++) {
                        int sample = Math.clamp((int) (mix[i] * volume), -32768, 32767);
                        audio[i * 2] = (byte) sample;
                        audio[i * 2 + 1] = (byte) (sample >> 8);
                    }
                    int offset = 0;
                    while (!closed && offset < FRAME) {
                        int written = output.write(audio, offset, FRAME - offset);
                        if (written <= 0) break;
                        offset += written;
                    }
                }
            } catch (Exception e) { if (!closed) fail(this, "Голос: устройство вывода отключено"); }
        }
        @Override public CompletionStage<?> onBinary(WebSocket socket, ByteBuffer data, boolean last) {
            if (binary.size() + data.remaining() > FRAME + 4) { close(); return null; }
            byte[] part = new byte[data.remaining()]; data.get(part); binary.writeBytes(part);
            if (last) {
                byte[] message = binary.toByteArray(); binary.reset();
                if (message.length == FRAME + 4 && ready) {
                    int id = ByteBuffer.wrap(message).getInt();
                    Peer peer = peers.get(id);
                    if (peer != null) {
                        byte[] frame = Arrays.copyOfRange(message, 4, message.length);
                        if (!peer.frames.offer(frame)) { peer.frames.poll(); peer.frames.offer(frame); }
                        peer.lastAudio = System.currentTimeMillis();
                    }
                }
            }
            socket.request(1);
            return null;
        }
        @Override public CompletionStage<?> onText(WebSocket socket, CharSequence data, boolean last) {
            if (text.length() + data.length() > 16384) { close(); return null; }
            text.append(data);
            if (last) {
                try {
                    var object = JsonParser.parseString(text.toString()).getAsJsonObject();
                    if ("peers".equals(object.get("event").getAsString())) {
                        Set<Integer> present = new HashSet<>();
                        for (var user : object.getAsJsonArray("users")) {
                            if (present.size() >= 32) break;
                            int id = user.getAsJsonObject().get("id").getAsInt();
                            String name = user.getAsJsonObject().get("name").getAsString().replaceAll("[§\\p{Cntrl}]", "");
                            present.add(id);
                            peers.computeIfAbsent(id, ignored -> new Peer(name.substring(0, Math.min(32, name.length()))));
                        }
                        peers.keySet().retainAll(present);
                    }
                } catch (Exception ignored) {}
                text.setLength(0);
            }
            socket.request(1);
            return null;
        }
        @Override public CompletionStage<?> onClose(WebSocket socket, int code, String reason) {
            if (!closed) fail(this, "Голос: отключён от сервера (" + code + ")");
            return null;
        }
        @Override public void onError(WebSocket socket, Throwable error) {
            if (!closed) fail(this, "Голос: соединение потеряно");
        }
        synchronized void close() {
            closed = true; ready = false; pushToTalk = false;
            if (ws != null) ws.abort();
            if (microphone != null) { microphone.stop(); microphone.close(); }
            if (output != null) { output.stop(); output.close(); }
            peers.clear();
        }
    }
}
