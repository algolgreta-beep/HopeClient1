package dev.wtfpolar.cosmetic.geo;

public class GeoCube {
	public GeoQuad[] quads = new GeoQuad[6];
	public Vec3F size;
	public Vec3F pivot = new Vec3F(0, 0, 0);
	public Vec3F rotation = new Vec3F(0, 0, 0);
	public float inflate = 0;
	public boolean mirror = false;

	public GeoCube(float sx, float sy, float sz) {
		this.size = new Vec3F(sx, sy, sz);
	}
}
