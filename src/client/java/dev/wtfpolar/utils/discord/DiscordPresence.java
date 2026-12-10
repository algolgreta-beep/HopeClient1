package dev.wtfpolar.utils.discord;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.RandomAccessFile;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

public final class DiscordPresence {

	private static final String APP_ID = "1574517388626497698";

	private static final String LOGO = "logo";
	private static final String LOGO_TEXT = "Apple Client";

	private static volatile String avatar = "https://cdn.discordapp.com/embed/avatars/0.png";
	private static final String SITE_NICK = "67";
	private static final String SITE_UID = "1337";

	private static final String TG_URL = "https://t.me/AppleClientt";
	private static final String DS_URL = "https://discord.gg/E24xasrkmD";

	private static final long REFRESH_MS = 15_000L;

	private static volatile Thread worker;
	private static RandomAccessFile pipe;
	private static boolean ready;
	private static long startSec;

	private DiscordPresence() {
	}

	public static synchronized void start() {
		if (worker != null) return;
		startSec = System.currentTimeMillis() / 1000L;
		Thread t = new Thread(DiscordPresence::loop, "Apple-DiscordRPC");
		t.setDaemon(true);
		worker = t;
		t.start();
	}

	public static void stop() {
		Thread t = worker;
		worker = null;
		if (t != null) {
			t.interrupt();
			try {
				t.join(1000L);
			} catch (InterruptedException ignored) {
			}
		}
	}

	private static void loop() {
		Thread self = Thread.currentThread();
		long nextSend = 0L;
		try {
			while (worker == self) {
				try {
					if (!ready) {
						if (!connect()) {
							Thread.sleep(10_000L);
							continue;
						}
						nextSend = 0L;
					}
					drain();
					long now = System.currentTimeMillis();
					if (now >= nextSend) {
						write(1, activityFrame(buildActivity()));
						nextSend = now + REFRESH_MS;
					}
					Thread.sleep(500L);
				} catch (InterruptedException e) {
					break;
				} catch (Throwable e) {
					log("соединение потеряно: " + e);
					close();
					Thread.sleep(5_000L);
				}
			}
		} catch (InterruptedException ignored) {
		} finally {
			try {
				if (ready) write(1, activityFrame(null));
			} catch (Throwable ignored) {
			}
			close();
		}
	}

	private static boolean connect() throws InterruptedException {
		for (int i = 0; i < 10; i++) {
			try {
				pipe = new RandomAccessFile("\\\\?\\pipe\\discord-ipc-" + i, "rw");
			} catch (Throwable e) {
				continue;
			}
			try {
				JsonObject hs = new JsonObject();
				hs.addProperty("v", 1);
				hs.addProperty("client_id", APP_ID);
				write(0, hs.toString());
				for (int w = 0; w < 50 && !ready; w++) {
					drain();
					if (!ready) Thread.sleep(100L);
				}
				if (ready) {
					log("подключено к discord-ipc-" + i);
					return true;
				}
				log("discord-ipc-" + i + " не ответил READY");
			} catch (InterruptedException e) {
				close();
				throw e;
			} catch (Throwable e) {
				log("discord-ipc-" + i + ": " + e);
			}
			close();
		}
		return false;
	}

	private static void drain() throws IOException {
		RandomAccessFile p = pipe;
		if (p == null) throw new IOException("pipe closed");
		while (p.length() >= 8) {
			int op = Integer.reverseBytes(p.readInt());
			int len = Integer.reverseBytes(p.readInt());
			if (len < 0 || len > 1 << 20) throw new IOException("bad frame");
			byte[] body = new byte[len];
			p.readFully(body);
			String json = new String(body, StandardCharsets.UTF_8);
			if (op == 1 && json.contains("\"READY\"")) {
				readAvatar(json);
				ready = true;
			} else if (op == 1 && json.contains("\"ERROR\"")) {
				log("ошибка от Discord: " + json);
			} else if (op == 2) {
				throw new IOException("Discord закрыл соединение: " + json);
			} else if (op == 3) {
				write(4, json);
			}
		}
	}

	private static JsonObject buildActivity() {
		JsonObject a = new JsonObject();
		a.addProperty("details", "Никнейм: " + SITE_NICK);
		a.addProperty("state", "UID: " + SITE_UID);

		JsonObject ts = new JsonObject();
		ts.addProperty("start", startSec);
		a.add("timestamps", ts);

		JsonObject assets = new JsonObject();
		assets.addProperty("large_image", LOGO);
		assets.addProperty("large_text", LOGO_TEXT);
		assets.addProperty("small_image", avatar);
		assets.addProperty("small_text", SITE_NICK);
		a.add("assets", assets);

		JsonArray buttons = new JsonArray();
		buttons.add(button("Телеграм", TG_URL));
		buttons.add(button("Дискорд", DS_URL));
		a.add("buttons", buttons);
		return a;
	}

	private static JsonObject button(String label, String url) {
		JsonObject b = new JsonObject();
		b.addProperty("label", label);
		b.addProperty("url", url);
		return b;
	}

	private static String activityFrame(JsonObject activity) {
		JsonObject args = new JsonObject();
		args.addProperty("pid", ProcessHandle.current().pid());
		if (activity == null) args.add("activity", JsonNull.INSTANCE);
		else args.add("activity", activity);
		JsonObject f = new JsonObject();
		f.addProperty("cmd", "SET_ACTIVITY");
		f.add("args", args);
		f.addProperty("nonce", Long.toString(System.nanoTime()));
		return f.toString();
	}

	private static void readAvatar(String json) {
		try {
			JsonObject user = JsonParser.parseString(json).getAsJsonObject()
					.getAsJsonObject("data").getAsJsonObject("user");
			if (user.has("avatar") && !user.get("avatar").isJsonNull()) {
				avatar = "https://cdn.discordapp.com/avatars/" + user.get("id").getAsString()
						+ "/" + user.get("avatar").getAsString() + ".png";
			}
		} catch (Throwable ignored) {
		}
	}

	private static void write(int op, String json) throws IOException {
		RandomAccessFile p = pipe;
		if (p == null) throw new IOException("pipe closed");
		byte[] data = json.getBytes(StandardCharsets.UTF_8);
		ByteBuffer buf = ByteBuffer.allocate(8 + data.length).order(ByteOrder.LITTLE_ENDIAN);
		buf.putInt(op).putInt(data.length).put(data);
		p.write(buf.array());
	}

	private static void close() {
		ready = false;
		RandomAccessFile p = pipe;
		pipe = null;
		if (p != null) {
			try {
				p.close();
			} catch (Throwable ignored) {
			}
		}
	}

	private static void log(String msg) {
		System.out.println("[Apple DiscordRPC] " + msg);
	}
}
