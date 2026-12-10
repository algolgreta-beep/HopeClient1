package dev.wtfpolar.module.impl.render;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.resource.Resource;
import net.minecraft.util.Identifier;
import dev.wtfpolar.cosmetic.CosmeticModel;
import dev.wtfpolar.cosmetic.ModelPosition;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@ModuleInfo(name = "Claude Cosmetics", desc = "Анимированные 3D крылья, питомец и рюкзак", category = Category.RENDER)
public class ClaudeCosmetics extends Module {
	private static final Map<String, CosmeticModel> CACHE = new ConcurrentHashMap<>();
	private static final String[][] ITEMS = {
			{"Крылья", "claude_wings"},
			{"Питомец", "claude_pet"},
			{"Рюкзак", "claude_backpack"}
	};
	private static ClaudeCosmetics INSTANCE;

	public final MultiBooleanSetting items = new MultiBooleanSetting(this, "Надеть",
			new BooleanSetting("Крылья", true),
			new BooleanSetting("Питомец", true),
			new BooleanSetting("Рюкзак", false)
	);

	public ClaudeCosmetics() {
		INSTANCE = this;
	}

	public static List<CosmeticModel> withLocal(List<CosmeticModel> site) {
		ClaudeCosmetics self = INSTANCE;
		if (self == null || !self.isEnabled()) return site;
		List<CosmeticModel> out = new ArrayList<>(site);
		for (String[] item : ITEMS) {
			if (!self.items.getValue(item[0])) continue;
			CosmeticModel model = load(item[1]);
			if (model == null) continue;
			out.removeIf(m -> m.type != null && m.type.equals(model.type));
			out.add(model);
		}
		return out;
	}

	public static CosmeticModel load(String id) {
		if (id == null || !id.startsWith("claude_")) return null;
		return CACHE.computeIfAbsent(id, ClaudeCosmetics::read);
	}

	private static CosmeticModel read(String id) {
		String base = "cosmetics/claude/" + id + "/";
		String def = text(base + "def.json");
		String model = text(base + "model.json");
		String anim = text(base + "anim.json");
		byte[] png = bytes(base + "texture.png");
		if (def == null || model == null || png == null) return null;
		try {
			JsonObject d = JsonParser.parseString(def).getAsJsonObject();
			CosmeticModel m = new CosmeticModel(id, d.get("name").getAsString(), d.get("type").getAsString());
			m.position = ModelPosition.byOrdinal(d.has("pos") ? d.get("pos").getAsInt() : 1);
			m.x = d.has("x") ? d.get("x").getAsFloat() : 0;
			m.y = d.has("y") ? d.get("y").getAsFloat() : 0;
			m.z = d.has("z") ? d.get("z").getAsFloat() : 0;
			m.scale = d.has("scale") ? d.get("scale").getAsFloat() : 1;
			m.rawModelJson = model;
			if (anim != null) m.animationJson = JsonParser.parseString(anim).getAsJsonObject();
			Identifier tex = Identifier.of("appleclient", "cosmetic/" + id);
			m.textureId = tex;
			MinecraftClient.getInstance().execute(() -> {
				try {
					NativeImage img = NativeImage.read(new ByteArrayInputStream(png));
					MinecraftClient.getInstance().getTextureManager()
							.registerTexture(tex, new NativeImageBackedTexture(tex::toString, img));
					m.textureReady = true;
				} catch (Exception e) {
					CACHE.remove(id);
				}
			});
			return m;
		} catch (Exception e) {
			return null;
		}
	}

	private static String text(String path) {
		byte[] b = bytes(path);
		return b == null ? null : new String(b, StandardCharsets.UTF_8);
	}

	private static byte[] bytes(String path) {
		try {
			var res = MinecraftClient.getInstance().getResourceManager().getResource(Identifier.of("client", path));
			if (res.isEmpty()) return null;
			Resource r = res.get();
			try (InputStream in = r.getInputStream()) {
				return in.readAllBytes();
			}
		} catch (Exception e) {
			return null;
		}
	}
}
