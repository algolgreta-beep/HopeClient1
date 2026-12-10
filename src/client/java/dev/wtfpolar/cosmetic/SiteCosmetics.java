package dev.wtfpolar.cosmetic;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import dev.wtfpolar.cloud.ApiBase;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class SiteCosmetics {
	public static String API = ApiBase.PRIMARY;
	private static final long REFRESH_MS = 2_000;
	private static final long SELF_REFRESH_MS = 2_000;

	private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

	private static final Map<UUID, List<CosmeticModel>> PLAYER_COSMETICS = new ConcurrentHashMap<>();

	private static final Map<String, CosmeticModel> TEMPLATES = new ConcurrentHashMap<>();
	private static boolean started = false;
	private static volatile long nextBind;
	private static volatile long nextHwidCheck;
	private static long nextAnnouncement;
	private static String shownAnnouncement = "";
	private static final Map<String, Boolean> APPLE_USERS = new ConcurrentHashMap<>();
	private static final Map<String, Long> LAST_SEEN_APPLE = new ConcurrentHashMap<>();
	public static boolean isAppleUser(String name) { return APPLE_USERS.getOrDefault(name.toLowerCase(Locale.ROOT), false); }

	private SiteCosmetics() {}

	public static void init() {
		if (started) return;
		started = true;
		Thread t = new Thread(() -> loop(false), "AppleClient-Cosmetics");
		t.setDaemon(true);
		t.start();
		Thread self = new Thread(() -> loop(true), "AppleClient-SelfCosmetics");
		self.setDaemon(true);
		self.start();
		Thread presence = new Thread(() -> {
			while (!Thread.currentThread().isInterrupted()) {
				try {
					MinecraftClient mc = MinecraftClient.getInstance();
					String name = java.util.concurrent.CompletableFuture.supplyAsync(() ->
							mc.player == null ? null : mc.player.getGameProfile().name(), mc).join();
					if (name != null) bindSession(name);
				} catch (Exception error) {
					System.err.println("[Globals] Presence refresh failed: " + error.getClass().getSimpleName());
				}
				try { Thread.sleep(5_000); } catch (InterruptedException e) { return; }
			}
		}, "AppleClient-Presence");
		presence.setDaemon(true);
		presence.start();
	}

	public static List<CosmeticModel> of(UUID uuid) {
		return PLAYER_COSMETICS.getOrDefault(uuid, List.of());
	}

	private static void loop(boolean selfOnly) {
		while (true) {
			try {
				sync(selfOnly);
			} catch (Throwable error) {
				System.err.println("[Cosmetics] Sync failed: " + error);
			}
			try {
				Thread.sleep(selfOnly ? SELF_REFRESH_MS : REFRESH_MS);
			} catch (InterruptedException e) {
				return;
			}
		}
	}

	private static void sync(boolean selfOnly) {
		MinecraftClient mc = MinecraftClient.getInstance();
		if (mc == null || mc.getSession() == null) return;
		if (!AccountLink.verified) AccountLink.checkAsync();

		var snapshot = java.util.concurrent.CompletableFuture.supplyAsync(() -> {
			Map<UUID, String> players = new java.util.LinkedHashMap<>();
			UUID self = mc.player == null ? null : mc.player.getUuid();
			if (mc.world != null) {
				for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
					players.put(player.getUuid(), player.getGameProfile().name());
				}
			}
			Map<UUID, String> roster = new java.util.LinkedHashMap<>(players);
			if (mc.getNetworkHandler() != null) {
				for (var entry : mc.getNetworkHandler().getPlayerList())
					roster.put(entry.getProfile().id(), entry.getProfile().name());
			}
			return new SyncSnapshot(self, mc.player == null ? mc.getSession().getUsername() : mc.player.getGameProfile().name(), players, roster);
		}, mc).join();
		if (selfOnly) {
			if (snapshot.self() != null) checkAnnouncement(mc);
			if (snapshot.self() != null) applyFor(snapshot.self(), fetchSelf(snapshot.sessionName()));
			return;
		}
		List<String> names = new ArrayList<>(snapshot.roster().values());
		for (int offset = 0; offset < names.size(); offset += 80) {
			try {
				JsonArray batch = new JsonArray();
				for (String name : names.subList(offset, Math.min(offset + 80, names.size()))) batch.add(name);
				JsonObject body = new JsonObject();
				body.add("names", batch);
				var response = ApiBase.send(HTTP, base -> HttpRequest.newBuilder(URI.create(base + "/api/client/roster"))
						.timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json")
						.POST(HttpRequest.BodyPublishers.ofString(body.toString())).build(), HttpResponse.BodyHandlers.ofString());
				if (response.statusCode() != 200) continue;
				for (JsonElement element : JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonArray("players")) {
					JsonObject player = element.getAsJsonObject();
					String name = player.get("name").getAsString();
					String key = name.toLowerCase(Locale.ROOT);
					boolean appleUser = player.get("appleUser").getAsBoolean();
					if (appleUser) LAST_SEEN_APPLE.put(key, System.currentTimeMillis());
					if (!appleUser && System.currentTimeMillis() - LAST_SEEN_APPLE.getOrDefault(key, 0L) < 120_000) continue;
					APPLE_USERS.put(key, appleUser);
					for (var loaded : snapshot.players().entrySet())
						if (!loaded.getKey().equals(snapshot.self()) && loaded.getValue().equalsIgnoreCase(name))
							applyFor(loaded.getKey(), player.getAsJsonArray("cosmetics"));
				}
			} catch (Exception error) {
				System.err.println("[Globals] Roster refresh failed: " + error.getClass().getSimpleName());
			}
		}
	}

	private record SyncSnapshot(UUID self, String sessionName, Map<UUID, String> players, Map<UUID, String> roster) {}

	private static void checkAnnouncement(MinecraftClient mc) {
		if (System.currentTimeMillis() < nextAnnouncement) return;
		nextAnnouncement = System.currentTimeMillis() + 30_000;
		try {
			var response = ApiBase.send(HTTP,
					base -> HttpRequest.newBuilder(URI.create(base + "/api/client/announcement?version=12132"))
							.timeout(Duration.ofSeconds(5)).GET().build(),
					HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() != 200) return;
			JsonObject notice = JsonParser.parseString(response.body()).getAsJsonObject();
			String id = notice.has("id") ? notice.get("id").getAsString() : "";
			String message = notice.has("message") ? notice.get("message").getAsString() : "";
			if (id.isBlank() || message.isBlank() || id.equals(shownAnnouncement)) return;
			shownAnnouncement = id;
			dev.wtfpolar.utils.notification.NotificationManager.send(
					"Обнова Apple: выйдите и перезайдите в игру",
					dev.wtfpolar.utils.notification.NotificationManager.Type.INFO, 60_000);
		} catch (Exception ignored) {}
	}

	private static void bindSession(String name) {
		if (System.currentTimeMillis() < nextBind) return;
		boolean session = AccountLink.verified && !AccountLink.token().isEmpty();
		String hwid = session ? "" : AccountLink.identityHwid();
		if (!session && hwid.isEmpty()) return;
		nextBind = System.currentTimeMillis() + 5_000;
		try {
			JsonObject body = new JsonObject();
			body.addProperty("minecraftName", name);
			if (!session) body.addProperty("hwid", hwid);
			var response = ApiBase.send(HTTP, base -> {
				var request = HttpRequest.newBuilder(URI.create(base + (session ? "/api/client/bind" : "/api/client/presence")))
						.timeout(Duration.ofSeconds(10)).header("Content-Type", "application/json");
				if (session) request.header("Authorization", "Bearer " + AccountLink.token());
				return request.POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
			}, HttpResponse.BodyHandlers.ofString());
			if (session && (response.statusCode() == 401 || response.statusCode() == 403)) {
				AccountLink.verified = false;
				nextBind = 0;
				System.err.println("[Globals] Session rejected; retrying presence through linked machine");
				return;
			}
			if (!session && (response.statusCode() == 200 || response.statusCode() == 409)) {
				var profile = JsonParser.parseString(response.body()).getAsJsonObject();
				if (profile.has("user")) AccountLink.applyHwidProfile(profile.getAsJsonObject("user"));
			}
		} catch (Exception ignored) {}
	}

	private static JsonArray fetchSelf(String sessionName) {

		JsonArray byAccount = fetchSelfByAccount();
		if (byAccount != null) return byAccount;
		JsonArray byHwid = fetchByHwid();
		if (byHwid != null) return byHwid;
		String name = AccountLink.displayName(sessionName);
		try {
			Path nameFile = FabricLoader.getInstance().getGameDir().resolve("appleclient").resolve("cosmetic-name.txt");
			if (Files.exists(nameFile)) {
				String ov = Files.readString(nameFile).trim();
				if (!ov.isEmpty()) name = ov;
			}
		} catch (Exception ignored) {
		}
		JsonArray live = fetchByName(name);
		return live != null && !live.isEmpty() ? live : readLauncherCache();
	}

	private static Path[] launcherRoots() {
		return new Path[] {
				FabricLoader.getInstance().getGameDir().resolve("appleclient"),
				Path.of("C:/AppleDlc/appleclient"),
				Path.of("C:/AppleDlc/Apple/appleclient"),
				Path.of("C:/AppleDlc/Apple")
		};
	}

	private static JsonArray readLauncherCache() {
		try {
			Path file = null;
			for (Path root : launcherRoots()) {
				Path candidate = root.resolve("cosmetics-equipped.json");
				if (Files.exists(candidate)) {
					file = candidate;
					break;
				}
			}
			if (file == null) return null;
			JsonObject state = JsonParser.parseString(Files.readString(file)).getAsJsonObject();

			String owner = state.has("username") && !state.get("username").isJsonNull()
					? state.get("username").getAsString() : "";
			if (owner.isBlank()) return null;
			if (AccountLink.verified && !owner.equalsIgnoreCase(AccountLink.username)) return null;
			JsonArray ids = state.getAsJsonArray("equipped");
			if (ids == null) return null;
			JsonArray result = new JsonArray();
			for (JsonElement id : ids) {
				JsonObject item = new JsonObject();
				item.addProperty("id", id.getAsString());
				result.add(item);
			}
			return result;
		} catch (Exception ignored) {
			return null;
		}
	}

	private static JsonArray fetchSelfByAccount() {
		if (!AccountLink.verified) return null;
		String token = AccountLink.token();
		if (token.isEmpty()) return null;
		try {
			HttpResponse<String> res = ApiBase.send(HTTP,
					base -> HttpRequest.newBuilder(URI.create(base + "/api/cosmetics/my"))
							.timeout(Duration.ofSeconds(10))
							.header("Authorization", "Bearer " + token)
							.GET()
							.build(),
					HttpResponse.BodyHandlers.ofString());
			if (res.statusCode() != 200) return null;
			JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();
			JsonArray equipped = json.getAsJsonArray("equipped");
			JsonArray arr = new JsonArray();
			if (equipped != null) {
				for (JsonElement e : equipped) {
					JsonObject o = new JsonObject();
					o.addProperty("id", e.getAsString());
					arr.add(o);
				}
			}
			return arr;
		} catch (Exception e) {
			return null;
		}
	}

	private static JsonArray fetchByName(String name) {
		try {
			var response = ApiBase.send(HTTP,
					base -> HttpRequest.newBuilder(URI.create(base + "/api/client/cosmetics/" + name))
							.timeout(Duration.ofSeconds(10)).GET().build(),
					HttpResponse.BodyHandlers.ofString());
			if (response.statusCode() != 200) return null;
			JsonObject json = JsonParser.parseString(response.body()).getAsJsonObject();
			JsonArray cosmetics = json.getAsJsonArray("cosmetics");
			APPLE_USERS.put(name.toLowerCase(Locale.ROOT), (json.has("appleUser") && json.get("appleUser").getAsBoolean())
					|| (cosmetics != null && !cosmetics.isEmpty()));
			return cosmetics;
		} catch (Exception e) {
			return null;
		}
	}

	private static JsonArray get(String path) throws Exception {
		HttpResponse<String> res = ApiBase.send(HTTP,
				base -> HttpRequest.newBuilder(URI.create(base + path))
						.timeout(Duration.ofSeconds(10)).GET().build(),
				HttpResponse.BodyHandlers.ofString());
		if (res.statusCode() != 200) return null;
		JsonObject json = JsonParser.parseString(res.body()).getAsJsonObject();
		return json.getAsJsonArray("cosmetics");
	}

	private static void applyFor(UUID uuid, JsonArray arr) {
		if (arr == null) return;
		List<CosmeticModel> list = new ArrayList<>();
		for (JsonElement el : arr) {
			String id = el.getAsJsonObject().get("id").getAsString();
			CosmeticModel m = TEMPLATES.computeIfAbsent(id, SiteCosmetics::loadTemplate);
			if (m != null) list.add(m);
		}
		if (list.equals(PLAYER_COSMETICS.get(uuid))) return;
		PLAYER_COSMETICS.put(uuid, List.copyOf(list));
		if (!list.isEmpty()) System.out.println("[Cosmetics] Applied " + list.size() + " items to " + uuid);
	}

	private static CosmeticModel loadTemplate(String id) {
		try {
			if (!id.matches("[a-zA-Z0-9_-]+")) throw new IllegalArgumentException("Invalid cosmetic id");
			Path dir = FabricLoader.getInstance().getGameDir().resolve("appleclient").resolve("cosmetics").resolve(id);
			if (!Files.exists(dir.resolve("def.json"))) {
				for (Path root : launcherRoots()) {
					Path candidate = root.resolve("cosmetics").resolve(id);
					if (Files.exists(candidate.resolve("def.json")) && Files.exists(candidate.resolve("texture.png"))
							&& Files.exists(candidate.resolve("model.json"))) {
						dir = candidate;
						break;
					}
				}
			}
			Files.createDirectories(dir);

			Path defPath = download(id, "def.json", dir);
			Path texPath = download(id, "texture.png", dir);
			Path modelPath = download(id, "model.json", dir);
			Path animPath = dir.resolve("anim.json");

			if (!Files.exists(animPath)) {
				try {
					download(id, "anim.json", dir);
				} catch (Exception animationError) {
					System.out.println("[Cosmetics] Animation unavailable for " + id + "; loading static model");
				}
			}

			JsonObject def = JsonParser.parseString(Files.readString(defPath)).getAsJsonObject();
			CosmeticModel m = new CosmeticModel(id,
					def.has("name") ? def.get("name").getAsString() : id,
					def.has("type") ? def.get("type").getAsString() : "");
			m.position = ModelPosition.byOrdinal(def.has("pos") ? def.get("pos").getAsInt() : 1);
			m.x = def.has("x") ? def.get("x").getAsFloat() : 0;
			m.y = def.has("y") ? def.get("y").getAsFloat() : 0;
			m.z = def.has("z") ? def.get("z").getAsFloat() : 0;
			m.yaw = def.has("yaw") ? def.get("yaw").getAsFloat() : 0;
			m.pitch = def.has("pitch") ? def.get("pitch").getAsFloat() : 0;
			m.roll = def.has("roll") ? def.get("roll").getAsFloat() : 0;
			m.scale = def.has("scale") ? def.get("scale").getAsFloat() : 1;
			m.height = def.has("height") ? def.get("height").getAsFloat() : 0;
			m.rawModelJson = Files.readString(modelPath);
			var geometry = dev.wtfpolar.cosmetic.geo.GeoModelParser.parse(m.rawModelJson);
			if (geometry == null || geometry.topLevelBones.isEmpty()) {
				throw new IllegalStateException("Invalid or empty geometry for " + id);
			}
			if (Files.exists(animPath)) {
				try {
					m.animationJson = JsonParser.parseString(Files.readString(animPath)).getAsJsonObject();
				} catch (Exception ignored) {
				}
			}

			byte[] png = Files.readAllBytes(texPath);
			Identifier texId = Identifier.of("appleclient", "cosmetic/" + id);
			m.textureId = texId;
			MinecraftClient.getInstance().execute(() -> {
				try {
					NativeImage img = NativeImage.read(new ByteArrayInputStream(png));
					MinecraftClient.getInstance().getTextureManager()
							.registerTexture(texId, new NativeImageBackedTexture(() -> texId.toString(), img));
					m.textureReady = true;
				} catch (Exception error) {
					TEMPLATES.remove(id, m);
					System.err.println("[Cosmetics] Texture registration failed for " + id + ": " + error);
				}
			});
			m.textureId = texId;
			System.out.println("[Cosmetics] Загружена косметика: " + m.name);
			return m;
		} catch (Exception e) {
			CosmeticModel bundled = loadBundledAngel(id);
			if (bundled != null) {
				System.out.println("[Cosmetics] Серверный Angel недоступен — использую встроенную модель");
				return bundled;
			}
			System.out.println("[Cosmetics] Не удалось загрузить " + id + ": " + e.getMessage());
			return null;
		}
	}

	private static CosmeticModel loadBundledAngel(String id) {
		String normalized = id == null ? "" : id.toLowerCase(Locale.ROOT);
		if (!normalized.equals("angel") && !normalized.endsWith("/angel")) return null;

		String base = "cosmetics/wings/angel/";
		String modelJson = readBundledText(Identifier.of("client", base + "model/angel.geo.json"));
		String animationJson = readBundledText(Identifier.of("client", base + "animations/angel.animation.json"));
		byte[] texture = readBundledBytes(Identifier.of("client", base + "textures/angel.png"));
		if (modelJson == null || texture == null) return null;

		CosmeticModel model = new CosmeticModel(id, "Angel", "wings");
		model.position = ModelPosition.BODY;
		model.rawModelJson = modelJson;
		if (animationJson != null) {
			try {
				model.animationJson = JsonParser.parseString(animationJson).getAsJsonObject();
			} catch (Exception ignored) {
			}
		}

		Identifier textureId = Identifier.of("appleclient", "cosmetic/" + id);
		model.textureId = textureId;
		MinecraftClient.getInstance().execute(() -> {
			try {
				NativeImage image = NativeImage.read(new ByteArrayInputStream(texture));
				MinecraftClient.getInstance().getTextureManager()
						.registerTexture(textureId, new NativeImageBackedTexture(() -> textureId.toString(), image));
				model.textureReady = true;
			} catch (Exception error) {
				TEMPLATES.remove(id, model);
				System.err.println("[Cosmetics] Bundled texture registration failed for " + id + ": " + error);
			}
		});
		model.textureId = textureId;
		return model;
	}

	private static String readBundledText(Identifier id) {
		byte[] bytes = readBundledBytes(id);
		return bytes == null ? null : new String(bytes, java.nio.charset.StandardCharsets.UTF_8);
	}

	private static byte[] readBundledBytes(Identifier id) {
		try {
			var optional = MinecraftClient.getInstance().getResourceManager().getResource(id);
			if (optional.isEmpty()) return null;
			Resource resource = optional.get();
			try (InputStream input = resource.getInputStream()) {
				return input.readAllBytes();
			}
		} catch (Exception ignored) {
			return null;
		}
	}

	private static Path download(String id, String file, Path dir) throws Exception {
		Path target = dir.resolve(file);
		if (Files.exists(target)) return target;
		HttpResponse<byte[]> res = ApiBase.send(HTTP,
				base -> HttpRequest.newBuilder(URI.create(base + "/cosmetics/" + id + "/" + file))
						.timeout(Duration.ofSeconds(10)).GET().build(),
				HttpResponse.BodyHandlers.ofByteArray());
		if (res.statusCode() != 200) throw new IllegalStateException(file + " -> " + res.statusCode());
		byte[] bytes = res.body();
		if (file.endsWith(".json")) {
			JsonParser.parseString(new String(bytes, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
		} else if (file.endsWith(".png")) {
			if (bytes.length < 8 || bytes[0] != (byte) 0x89 || bytes[1] != 'P' || bytes[2] != 'N' || bytes[3] != 'G')
				throw new IllegalStateException("Invalid PNG response for " + id);
		}
		Files.write(target, res.body());
		return target;
	}

	private static String cachedHwid = null;

	private static JsonArray fetchByHwid() {
		long now = System.currentTimeMillis();
		if (now < nextHwidCheck) return null;
		String nativeId = nativeHwid();
		String javaId = hwid();
		for (String id : new String[] { nativeId, javaId }) {
			if (id.isEmpty()) continue;
			try {
				JsonArray arr = get("/api/client/cosmetics/hwid/" + id);
				if (arr != null && !arr.isEmpty()) return arr;
			} catch (Exception ignored) {
			}
		}
		nextHwidCheck = now + 30_000;
		return null;
	}

	private static String nativeHwid() {
		try {
			String value = dev.wtfpolar.utils.security.NativeGuard.hwid();
			return value == null ? "" : value.trim();
		} catch (Throwable ignored) {
			return "";
		}
	}

	private static String hwid() {
		if (cachedHwid != null) return cachedHwid;
		try {
			String guid = exec("reg query \"HKLM\\SOFTWARE\\Microsoft\\Cryptography\" /v MachineGuid");
			String uuid = exec("wmic csproduct get uuid");
			String g = guid == null ? "" : guid.replaceAll("(?s).*MachineGuid\\s+REG_SZ\\s+(\\S+).*", "$1").trim();
			String u = "";
			if (uuid != null) {
				for (String line : uuid.split("\n")) {
					line = line.trim();
					if (!line.isEmpty() && !line.equals("UUID")) { u = line; break; }
				}
			}
			java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
			byte[] hash = md.digest((g + ":" + u).getBytes(java.nio.charset.StandardCharsets.UTF_8));
			StringBuilder sb = new StringBuilder();
			for (int i = 0; i < 16; i++) sb.append(String.format("%02x", hash[i]));
			cachedHwid = sb.toString();
		} catch (Exception e) {
			cachedHwid = "";
		}
		return cachedHwid;
	}

	private static String exec(String cmd) {
		try {
			Process p = Runtime.getRuntime().exec(cmd);
			String out = new String(p.getInputStream().readAllBytes());
			p.waitFor();
			return out;
		} catch (Exception e) {
			return null;
		}
	}
}
