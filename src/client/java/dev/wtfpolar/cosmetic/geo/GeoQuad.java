package dev.wtfpolar.cosmetic.geo;

public class GeoQuad {
	public GeoVertex[] vertices;
	public Vec3F normal;

	public GeoQuad(GeoVertex[] vertices, float nx, float ny, float nz) {
		this.vertices = vertices;
		this.normal = new Vec3F(nx, ny, nz);
	}
}
