package dev.wtfpolar.cosmetic.geo;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.util.HashMap;
import java.util.Map;

public class GeoModelParser {

	public static GeoModel parse(String json) {
		try {
			return parseModel(JsonParser.parseString(json).getAsJsonObject());
		} catch (Exception e) {
			return null;
		}
	}

	private static GeoModel parseModel(JsonObject root) {
		JsonArray geoArr = root.getAsJsonArray("minecraft:geometry");
		if (geoArr == null || geoArr.isEmpty()) return null;

		JsonObject geo = geoArr.get(0).getAsJsonObject();
		JsonObject desc = geo.getAsJsonObject("description");
		int tw = desc != null && desc.has("texture_width") ? desc.get("texture_width").getAsInt() : 64;
		int th = desc != null && desc.has("texture_height") ? desc.get("texture_height").getAsInt() : 64;

		GeoModel model = new GeoModel();
		model.textureWidth = tw;
		model.textureHeight = th;

		JsonArray bones = geo.getAsJsonArray("bones");
		if (bones == null) return model;

		Map<String, GeoBone> map = new HashMap<>();
		for (JsonElement el : bones) {
			GeoBone bone = parseBone(el.getAsJsonObject(), tw, th);
			map.put(bone.name, bone);
		}
		for (JsonElement el : bones) {
			JsonObject obj = el.getAsJsonObject();
			GeoBone bone = map.get(obj.get("name").getAsString());
			if (obj.has("parent")) {
				GeoBone parent = map.get(obj.get("parent").getAsString());
				if (parent != null) {
					parent.childBones.add(bone);
					bone.parent = parent;
					continue;
				}
			}
			model.topLevelBones.add(bone);
		}
		return model;
	}

	private static GeoBone parseBone(JsonObject obj, int tw, int th) {
		GeoBone bone = new GeoBone(obj.get("name").getAsString());
		if (obj.has("pivot")) {
			JsonArray p = obj.getAsJsonArray("pivot");
			bone.rotationPointX = -p.get(0).getAsFloat();
			bone.rotationPointY = p.get(1).getAsFloat();
			bone.rotationPointZ = p.get(2).getAsFloat();
		}
		if (obj.has("rotation")) {
			JsonArray r = obj.getAsJsonArray("rotation");
			bone.setRotationX((float) Math.toRadians(-r.get(0).getAsFloat()));
			bone.setRotationY((float) Math.toRadians(-r.get(1).getAsFloat()));
			bone.setRotationZ((float) Math.toRadians(r.get(2).getAsFloat()));
		}
		if (obj.has("cubes")) {
			for (JsonElement el : obj.getAsJsonArray("cubes")) {
				bone.childCubes.add(parseCube(el.getAsJsonObject(), tw, th));
			}
		}
		return bone;
	}

	private static GeoCube parseCube(JsonObject obj, int tw, int th) {
		float[] origin = floatArr(obj, "origin", new float[]{0, 0, 0});
		float[] size = floatArr(obj, "size", new float[]{1, 1, 1});
		float[] pivot = floatArr(obj, "pivot", origin.clone());
		float[] rotation = floatArr(obj, "rotation", new float[]{0, 0, 0});
		float inflate = obj.has("inflate") ? obj.get("inflate").getAsFloat() : 0;
		boolean mirror = obj.has("mirror") && obj.get("mirror").getAsBoolean();

		GeoCube cube = new GeoCube(size[0], size[1], size[2]);
		cube.pivot = new Vec3F(-pivot[0], pivot[1], pivot[2]);
		cube.rotation = new Vec3F(
				(float) Math.toRadians(-rotation[0]),
				(float) Math.toRadians(-rotation[1]),
				(float) Math.toRadians(rotation[2]));
		cube.inflate = inflate;
		cube.mirror = mirror;
		buildCubeQuads(cube, origin, size, inflate, obj, tw, th);
		return cube;
	}

	private static void buildCubeQuads(GeoCube cube, float[] origin, float[] size, float inflate, JsonObject obj, int tw, int th) {
		float ox = origin[0] - inflate;
		float oy = origin[1] - inflate;
		float oz = origin[2] - inflate;
		float sx = size[0] + inflate * 2;
		float sy = size[1] + inflate * 2;
		float sz = size[2] + inflate * 2;

		float u = 0, v = 0;
		boolean perFace = false;
		JsonObject uvObj = null;
		if (obj.has("uv")) {
			JsonElement uvEl = obj.get("uv");
			if (uvEl.isJsonArray()) {
				JsonArray arr = uvEl.getAsJsonArray();
				u = arr.get(0).getAsFloat();
				v = arr.get(1).getAsFloat();
			} else if (uvEl.isJsonObject()) {
				perFace = true;
				uvObj = uvEl.getAsJsonObject();
			}
		}

		float x1 = -(ox + sx) / 16f;
		float y1 = oy / 16f;
		float z1 = oz / 16f;
		float x2 = -ox / 16f;
		float y2 = (oy + sy) / 16f;
		float z2 = (oz + sz) / 16f;

		if (perFace) {
			cube.quads[0] = quadPerFace(uvObj, "west", x1, y1, z1, x1, y2, z2, -1, 0, 0, tw, th);
			cube.quads[1] = quadPerFace(uvObj, "east", x2, y1, z1, x2, y2, z2, 1, 0, 0, tw, th);
			cube.quads[2] = quadPerFace(uvObj, "down", x1, y1, z1, x2, y1, z2, 0, -1, 0, tw, th);
			cube.quads[3] = quadPerFace(uvObj, "up", x1, y2, z1, x2, y2, z2, 0, 1, 0, tw, th);
			cube.quads[4] = quadPerFace(uvObj, "north", x1, y1, z1, x2, y2, z1, 0, 0, -1, tw, th);
			cube.quads[5] = quadPerFace(uvObj, "south", x1, y1, z2, x2, y2, z2, 0, 0, 1, tw, th);
		} else {
			cube.quads[0] = quadBox("west", x1, y1, z1, x1, y2, z2, -1, 0, 0, u, v, sx, sy, sz, tw, th);
			cube.quads[1] = quadBox("east", x2, y1, z1, x2, y2, z2, 1, 0, 0, u, v, sx, sy, sz, tw, th);
			cube.quads[2] = quadBox("down", x1, y1, z1, x2, y1, z2, 0, -1, 0, u, v, sx, sy, sz, tw, th);
			cube.quads[3] = quadBox("up", x1, y2, z1, x2, y2, z2, 0, 1, 0, u, v, sx, sy, sz, tw, th);
			cube.quads[4] = quadBox("north", x1, y1, z1, x2, y2, z1, 0, 0, -1, u, v, sx, sy, sz, tw, th);
			cube.quads[5] = quadBox("south", x1, y1, z2, x2, y2, z2, 0, 0, 1, u, v, sx, sy, sz, tw, th);
		}
	}

	private static GeoQuad quadPerFace(JsonObject uvObj, String face,
										 float x1, float y1, float z1, float x2, float y2, float z2,
										 float nx, float ny, float nz, int tw, int th) {
		if (uvObj == null || !uvObj.has(face)) return null;
		JsonObject f = uvObj.getAsJsonObject(face);
		JsonArray uv = f.getAsJsonArray("uv");
		JsonArray uvSize = f.getAsJsonArray("uv_size");
		float fu = uv.get(0).getAsFloat() / tw;
		float fv = uv.get(1).getAsFloat() / th;
		float fw = uvSize.get(0).getAsFloat() / tw;
		float fh = uvSize.get(1).getAsFloat() / th;
		return new GeoQuad(faceVerts(face, x1, y1, z1, x2, y2, z2, fu, fv, fw, fh), nx, ny, nz);
	}

	private static GeoQuad quadBox(String face,
									float x1, float y1, float z1, float x2, float y2, float z2,
									float nx, float ny, float nz,
									float u, float v, float sx, float sy, float sz, int tw, int th) {
		float fu, fv, fw, fh;
		switch (face) {
			case "north" -> { fu = (u + sz + sx) / tw; fv = (v + sz) / th; fw = sx / tw; fh = sy / th; }
			case "south" -> { fu = (u + sz + sx + sx) / tw; fv = (v + sz) / th; fw = sx / tw; fh = sy / th; }
			case "east" -> { fu = u / tw; fv = (v + sz) / th; fw = sz / tw; fh = sy / th; }
			case "west" -> { fu = (u + sz + sx) / tw; fv = (v + sz) / th; fw = sz / tw; fh = sy / th; }
			case "up" -> { fu = (u + sz) / tw; fv = v / th; fw = sx / tw; fh = sz / th; }
			default -> { fu = (u + sz + sx) / tw; fv = v / th; fw = sx / tw; fh = sz / th; }
		}
		return new GeoQuad(faceVerts(face, x1, y1, z1, x2, y2, z2, fu, fv, fw, fh), nx, ny, nz);
	}

	private static GeoVertex[] faceVerts(String face, float x1, float y1, float z1, float x2, float y2, float z2,
										 float u, float v, float w, float h) {
		float u2 = u + w;
		float v2 = v + h;
		return switch (face) {
			case "north" -> new GeoVertex[]{
					new GeoVertex(x2, y2, z1, u, v), new GeoVertex(x1, y2, z1, u2, v),
					new GeoVertex(x1, y1, z1, u2, v2), new GeoVertex(x2, y1, z1, u, v2)};
			case "south" -> new GeoVertex[]{
					new GeoVertex(x1, y2, z2, u, v), new GeoVertex(x2, y2, z2, u2, v),
					new GeoVertex(x2, y1, z2, u2, v2), new GeoVertex(x1, y1, z2, u, v2)};
			case "east" -> new GeoVertex[]{
					new GeoVertex(x2, y2, z2, u, v), new GeoVertex(x2, y2, z1, u2, v),
					new GeoVertex(x2, y1, z1, u2, v2), new GeoVertex(x2, y1, z2, u, v2)};
			case "west" -> new GeoVertex[]{
					new GeoVertex(x1, y2, z1, u, v), new GeoVertex(x1, y2, z2, u2, v),
					new GeoVertex(x1, y1, z2, u2, v2), new GeoVertex(x1, y1, z1, u, v2)};
			case "up" -> new GeoVertex[]{
					new GeoVertex(x1, y2, z1, u, v), new GeoVertex(x1, y2, z2, u, v2),
					new GeoVertex(x2, y2, z2, u2, v2), new GeoVertex(x2, y2, z1, u2, v)};
			default -> new GeoVertex[]{
					new GeoVertex(x2, y1, z1, u, v), new GeoVertex(x2, y1, z2, u, v2),
					new GeoVertex(x1, y1, z2, u2, v2), new GeoVertex(x1, y1, z1, u2, v)};
		};
	}

	private static float[] floatArr(JsonObject obj, String key, float[] def) {
		if (!obj.has(key)) return def;
		JsonArray arr = obj.getAsJsonArray(key);
		float[] out = new float[arr.size()];
		for (int i = 0; i < arr.size(); i++) out[i] = arr.get(i).getAsFloat();
		return out;
	}
}
