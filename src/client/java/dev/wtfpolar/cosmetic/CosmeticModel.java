package dev.wtfpolar.cosmetic;

import com.google.gson.JsonObject;
import net.minecraft.util.Identifier;

public class CosmeticModel {
	public final String id;
	public final String name;
	public final String type;
	public ModelPosition position = ModelPosition.BODY;
	public float scale = 1, x, y, z, yaw, pitch, roll, height;
	public String rawModelJson;
	public JsonObject animationJson;
	public Identifier textureId;
	public volatile boolean textureReady;

	public CosmeticModel(String id, String name, String type) {
		this.id = id;
		this.name = name;
		this.type = type;
	}
}
