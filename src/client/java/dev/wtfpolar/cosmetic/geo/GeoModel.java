package dev.wtfpolar.cosmetic.geo;

import java.util.ArrayList;
import java.util.List;

public class GeoModel {
	public List<GeoBone> topLevelBones = new ArrayList<>();
	public int textureWidth = 64;
	public int textureHeight = 64;

	public GeoBone getBone(String name) {
		for (GeoBone b : topLevelBones) {
			GeoBone found = getBoneRecursively(name, b);
			if (found != null) return found;
		}
		return null;
	}

	private GeoBone getBoneRecursively(String name, GeoBone bone) {
		if (bone.name.equals(name)) return bone;
		for (GeoBone child : bone.childBones) {
			GeoBone found = getBoneRecursively(name, child);
			if (found != null) return found;
		}
		return null;
	}
}
