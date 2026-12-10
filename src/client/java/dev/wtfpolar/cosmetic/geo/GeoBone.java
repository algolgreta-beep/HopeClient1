package dev.wtfpolar.cosmetic.geo;

import java.util.ArrayList;
import java.util.List;

public class GeoBone {
	public GeoBone parent;
	public List<GeoBone> childBones = new ArrayList<>();
	public List<GeoCube> childCubes = new ArrayList<>();
	public String name;
	public boolean isHidden = false;
	public float rotationPointX, rotationPointY, rotationPointZ;
	private float rotateX, rotateY, rotateZ;
	private float positionX, positionY, positionZ;
	private float scaleX = 1, scaleY = 1, scaleZ = 1;

	public GeoBone(String name) {
		this.name = name;
	}

	public float getRotationX() { return rotateX; }
	public float getRotationY() { return rotateY; }
	public float getRotationZ() { return rotateZ; }
	public void setRotationX(float v) { rotateX = v; }
	public void setRotationY(float v) { rotateY = v; }
	public void setRotationZ(float v) { rotateZ = v; }
	public float getPositionX() { return positionX; }
	public float getPositionY() { return positionY; }
	public float getPositionZ() { return positionZ; }
	public void setPositionX(float v) { positionX = v; }
	public void setPositionY(float v) { positionY = v; }
	public void setPositionZ(float v) { positionZ = v; }
	public float getScaleX() { return scaleX; }
	public float getScaleY() { return scaleY; }
	public float getScaleZ() { return scaleZ; }
	public void setScaleX(float v) { scaleX = v; }
	public void setScaleY(float v) { scaleY = v; }
	public void setScaleZ(float v) { scaleZ = v; }
}
