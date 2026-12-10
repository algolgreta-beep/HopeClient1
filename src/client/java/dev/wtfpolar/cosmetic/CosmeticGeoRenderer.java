package dev.wtfpolar.cosmetic;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import net.minecraft.client.model.ModelPart;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.math.RotationAxis;
import org.joml.Matrix3f;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import dev.wtfpolar.cosmetic.geo.GeoBone;
import dev.wtfpolar.cosmetic.geo.GeoCube;
import dev.wtfpolar.cosmetic.geo.GeoModel;
import dev.wtfpolar.cosmetic.geo.GeoModelParser;
import dev.wtfpolar.cosmetic.geo.GeoQuad;
import dev.wtfpolar.cosmetic.geo.GeoVertex;

import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;

public class CosmeticGeoRenderer {
	private static final CosmeticGeoRenderer INSTANCE = new CosmeticGeoRenderer();

	public static CosmeticGeoRenderer get() {
		return INSTANCE;
	}

	private final Map<String, GeoModel> modelCache = new ConcurrentHashMap<>();
	private final Map<String, AnimData> animCache = new ConcurrentHashMap<>();
	private final Map<String, Long> animStart = new ConcurrentHashMap<>();
	private final Map<String, Map<String, float[]>> initialBones = new ConcurrentHashMap<>();

	public void render(CosmeticModel model, MatrixStack matrices, VertexConsumer vc, int light, PlayerEntityModel playerModel) {
		if (model == null || model.textureId == null || vc == null) return;
		GeoModel geo = getOrParseModel(model);
		if (geo == null) return;
		AnimData anim = getOrParseAnimation(model);
		if (anim != null) applyAnimations(geo, anim, model.id);

		matrices.push();
		if (playerModel != null) transformToPosition(model, playerModel, matrices);
		if (!"dragon_figure_test".equals(model.id)) {
			matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(180));
		}
		matrices.scale(model.scale, model.scale, model.scale);
		matrices.translate(model.x, model.y, model.z);
		matrices.multiply(RotationAxis.POSITIVE_Y.rotationDegrees(model.yaw));
		matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(model.pitch));
		matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(model.roll));

		for (GeoBone bone : geo.topLevelBones) renderBone(bone, matrices, vc, light);
		matrices.pop();
	}

	public void transformToPosition(CosmeticModel model, PlayerEntityModel playerModel, MatrixStack matrices) {
		if (playerModel == null) return;

		String cosmeticKey = ((model.type == null ? "" : model.type) + " "
				+ (model.id == null ? "" : model.id) + " "
				+ (model.name == null ? "" : model.name)).toLowerCase(java.util.Locale.ROOT);
		boolean looksLikeHat = cosmeticKey.contains("hat") || cosmeticKey.contains("head")
				|| cosmeticKey.contains("cap") || cosmeticKey.contains("шап") || cosmeticKey.contains("голов");
		ModelPosition attachPosition = looksLikeHat ? ModelPosition.HEAD : model.position;
		ModelPart part = switch (attachPosition) {
			case HEAD, ABOVE_HEAD -> playerModel.head;
			case BODY -> playerModel.body;
			case RIGHT_ARM -> playerModel.rightArm;
			case LEFT_ARM -> playerModel.leftArm;
			case RIGHT_LEG -> playerModel.rightLeg;
			case LEFT_LEG -> playerModel.leftLeg;
			default -> null;
		};
		if (part != null) part.applyTransform(matrices);
		if (looksLikeHat && ("cosmetic_60".equals(model.id) || cosmeticKey.contains("chicken hat"))) {
			matrices.translate(0, -7.0f / 16.0f, 0);
		} else if (looksLikeHat && ("cosmetic_61".equals(model.id) || "frog hat".equalsIgnoreCase(model.name))) {
			matrices.translate(0, -7.0f / 16.0f, 0);
		}
		if ("pet".equals(model.type) || "pets".equals(model.type)) {

			matrices.translate(model.x < 0 ? 2.0f / 16.0f : -2.0f / 16.0f, 0, 0);
		}
		if (model.position == ModelPosition.BODY &&
				("wings".equals(model.type) || "backpacks".equals(model.type)
						|| "backpack".equals(model.type))) {

			float offsetPixels = "wings".equals(model.type) ? 5.0f : 4.0f;
			matrices.translate(0, offsetPixels / 16.0f, 0);
		}
	}

	private void renderBone(GeoBone bone, MatrixStack matrices, VertexConsumer vc, int light) {
		if (bone.isHidden) return;
		matrices.push();
		GeckoRenderHelper.translate(bone, matrices);
		GeckoRenderHelper.moveToPivot(bone, matrices);
		GeckoRenderHelper.rotate(bone, matrices);
		GeckoRenderHelper.scale(bone, matrices);
		GeckoRenderHelper.moveBackFromPivot(bone, matrices);

		for (GeoCube cube : bone.childCubes) renderCube(cube, matrices, vc, light);
		for (GeoBone child : bone.childBones) renderBone(child, matrices, vc, light);
		matrices.pop();
	}

	private void renderCube(GeoCube cube, MatrixStack matrices, VertexConsumer vc, int light) {
		matrices.push();
		GeckoRenderHelper.moveToPivot(cube, matrices);
		GeckoRenderHelper.rotate(cube, matrices);
		GeckoRenderHelper.moveBackFromPivot(cube, matrices);

		Matrix4f posMat = matrices.peek().getPositionMatrix();
		Matrix3f normMat = matrices.peek().getNormalMatrix();

		for (GeoQuad quad : cube.quads) {
			if (quad == null) continue;
			Vector3f n = normMat.transform(new Vector3f(quad.normal.x, quad.normal.y, quad.normal.z));
			float nx = n.x(), ny = n.y(), nz = n.z();
			if ((cube.size.y == 0 || cube.size.z == 0) && nx < 0) nx = -nx;
			if ((cube.size.x == 0 || cube.size.z == 0) && ny < 0) ny = -ny;
			if ((cube.size.x == 0 || cube.size.y == 0) && nz < 0) nz = -nz;
			for (GeoVertex vertex : quad.vertices) {
				vc.vertex(posMat, vertex.position.x, vertex.position.y, vertex.position.z)
						.color(1f, 1f, 1f, 1f)
						.texture(vertex.textureU, vertex.textureV)
						.overlay(OverlayTexture.DEFAULT_UV)
						.light(light)
						.normal(nx, ny, nz);
			}
		}
		matrices.pop();
	}

	private GeoModel getOrParseModel(CosmeticModel model) {
		return modelCache.computeIfAbsent(model.id, id -> {
			GeoModel geo = GeoModelParser.parse(model.rawModelJson);
			if (geo != null) saveInitialBones(id, geo);
			return geo;
		});
	}

	private void saveInitialBones(String id, GeoModel geo) {
		Map<String, float[]> map = new HashMap<>();
		for (GeoBone b : geo.topLevelBones) saveBone(b, map);
		initialBones.put(id, map);
	}

	private void saveBone(GeoBone b, Map<String, float[]> map) {
		map.put(b.name, new float[]{
				b.getRotationX(), b.getRotationY(), b.getRotationZ(),
				b.getPositionX(), b.getPositionY(), b.getPositionZ(),
				b.getScaleX(), b.getScaleY(), b.getScaleZ()});
		for (GeoBone c : b.childBones) saveBone(c, map);
	}

	private AnimData getOrParseAnimation(CosmeticModel model) {
		if (model.animationJson == null) return null;
		return animCache.computeIfAbsent(model.id, id -> {
			AnimData data = new AnimData();
			JsonObject root = model.animationJson;
			if (!root.has("animations")) return null;
			JsonObject anims = root.getAsJsonObject("animations");
			var it = anims.entrySet().iterator();
			if (!it.hasNext()) return null;
			JsonObject anim = null;
			for (Map.Entry<String, JsonElement> entry : anims.entrySet()) {
				String name = entry.getKey().toLowerCase(java.util.Locale.ROOT);
				if (name.endsWith(".idle") || name.endsWith("_idle") || name.equals("idle")) {
					anim = entry.getValue().getAsJsonObject();
					break;
				}
			}
			if (anim == null) {
				for (Map.Entry<String, JsonElement> entry : anims.entrySet()) {
					if (!entry.getKey().toLowerCase(java.util.Locale.ROOT).contains("gui")) {
						anim = entry.getValue().getAsJsonObject();
						break;
					}
				}
			}
			if (anim == null) return null;
			data.loop = anim.has("loop") && anim.get("loop").getAsBoolean();
			data.length = anim.has("animation_length") ? anim.get("animation_length").getAsFloat() : 1f;
			if (anim.has("bones")) {
				for (Map.Entry<String, JsonElement> e : anim.getAsJsonObject("bones").entrySet()) {
					JsonObject channels = e.getValue().getAsJsonObject();
					BoneAnim ba = new BoneAnim();
					if (channels.has("rotation")) ba.rotation = parseKeys(channels.get("rotation"));
					if (channels.has("position")) ba.position = parseKeys(channels.get("position"));
					if (channels.has("scale")) ba.scale = parseKeys(channels.get("scale"));
					data.bones.put(e.getKey(), ba);
				}
			}
			return data;
		});
	}

	private TreeMap<Float, float[]> parseKeys(JsonElement el) {
		TreeMap<Float, float[]> keys = new TreeMap<>();
		if (!el.isJsonObject()) return keys;
		for (Map.Entry<String, JsonElement> e : el.getAsJsonObject().entrySet()) {
			try {
				float t = Float.parseFloat(e.getKey());
				JsonElement val = e.getValue();
				float[] v = new float[3];
				if (val.isJsonObject() && val.getAsJsonObject().has("vector")) {
					var arr = val.getAsJsonObject().getAsJsonArray("vector");
					v[0] = arr.get(0).getAsFloat();
					v[1] = arr.get(1).getAsFloat();
					v[2] = arr.get(2).getAsFloat();
				} else if (val.isJsonArray()) {
					var arr = val.getAsJsonArray();
					v[0] = arr.get(0).getAsFloat();
					v[1] = arr.get(1).getAsFloat();
					v[2] = arr.get(2).getAsFloat();
				}
				keys.put(t, v);
			} catch (NumberFormatException ignored) {
			}
		}
		return keys;
	}

	private void applyAnimations(GeoModel geo, AnimData anim, String id) {
		Map<String, float[]> initial = initialBones.get(id);
		if (initial == null) return;
		long start = animStart.computeIfAbsent(id, k -> System.currentTimeMillis());
		float elapsed = (System.currentTimeMillis() - start) / 1000f;
		float t = anim.loop && anim.length > 0 ? elapsed % anim.length : Math.min(elapsed, anim.length);

		for (GeoBone b : geo.topLevelBones) resetBone(b, initial);

		for (Map.Entry<String, BoneAnim> e : anim.bones.entrySet()) {
			GeoBone bone = geo.getBone(e.getKey());
			if (bone == null) continue;
			float[] base = initial.getOrDefault(e.getKey(), new float[]{0, 0, 0, 0, 0, 0, 1, 1, 1});
			BoneAnim ba = e.getValue();
			if (!ba.rotation.isEmpty()) {
				float[] v = lerp(ba.rotation, t);
				bone.setRotationX(base[0] + (float) Math.toRadians(-v[0]));
				bone.setRotationY(base[1] + (float) Math.toRadians(-v[1]));
				bone.setRotationZ(base[2] + (float) Math.toRadians(v[2]));
			}
			if (!ba.position.isEmpty()) {
				float[] v = lerp(ba.position, t);
				bone.setPositionX(base[3] + v[0]);
				bone.setPositionY(base[4] + v[1]);
				bone.setPositionZ(base[5] + v[2]);
			}
			if (!ba.scale.isEmpty()) {
				float[] v = lerp(ba.scale, t);
				bone.setScaleX(base[6] * v[0]);
				bone.setScaleY(base[7] * v[1]);
				bone.setScaleZ(base[8] * v[2]);
			}
		}
	}

	private void resetBone(GeoBone b, Map<String, float[]> initial) {
		float[] v = initial.get(b.name);
		if (v != null) {
			b.setRotationX(v[0]);
			b.setRotationY(v[1]);
			b.setRotationZ(v[2]);
			b.setPositionX(v[3]);
			b.setPositionY(v[4]);
			b.setPositionZ(v[5]);
			b.setScaleX(v[6]);
			b.setScaleY(v[7]);
			b.setScaleZ(v[8]);
		}
		for (GeoBone c : b.childBones) resetBone(c, initial);
	}

	private float[] lerp(TreeMap<Float, float[]> keys, float t) {
		if (keys.isEmpty()) return new float[]{0, 0, 0};
		Map.Entry<Float, float[]> lo = keys.floorEntry(t);
		Map.Entry<Float, float[]> hi = keys.ceilingEntry(t);
		if (lo == null) return hi.getValue();
		if (hi == null) return lo.getValue();
		if (lo.getKey().equals(hi.getKey())) return lo.getValue();
		float k = (t - lo.getKey()) / (hi.getKey() - lo.getKey());
		return new float[]{
				lo.getValue()[0] + k * (hi.getValue()[0] - lo.getValue()[0]),
				lo.getValue()[1] + k * (hi.getValue()[1] - lo.getValue()[1]),
				lo.getValue()[2] + k * (hi.getValue()[2] - lo.getValue()[2])};
	}

	private static class BoneAnim {
		TreeMap<Float, float[]> rotation = new TreeMap<>();
		TreeMap<Float, float[]> position = new TreeMap<>();
		TreeMap<Float, float[]> scale = new TreeMap<>();
	}

	private static class AnimData {
		boolean loop;
		float length = 1;
		Map<String, BoneAnim> bones = new HashMap<>();
	}
}
