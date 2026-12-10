package dev.wtfpolar.cosmetic.geo;

public class GeoVertex {
	public Vec3F position;
	public float textureU, textureV;

	public GeoVertex(float x, float y, float z, float u, float v) {
		this.position = new Vec3F(x, y, z);
		this.textureU = u;
		this.textureV = v;
	}
}
