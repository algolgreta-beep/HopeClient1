package dev.wtfpolar.cosmetic;

import net.minecraft.client.util.math.MatrixStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import dev.wtfpolar.cosmetic.geo.GeoBone;
import dev.wtfpolar.cosmetic.geo.GeoCube;

public class GeckoRenderHelper {
	private static final Vector3f POSITIVE_X = new Vector3f(1, 0, 0);
	private static final Vector3f POSITIVE_Y = new Vector3f(0, 1, 0);
	private static final Vector3f POSITIVE_Z = new Vector3f(0, 0, 1);

	public static void translate(GeoBone bone, MatrixStack matrices) {
		matrices.translate(-bone.getPositionX() / 16f, bone.getPositionY() / 16f, bone.getPositionZ() / 16f);
	}

	public static void moveToPivot(GeoBone bone, MatrixStack matrices) {
		matrices.translate(bone.rotationPointX / 16f, bone.rotationPointY / 16f, bone.rotationPointZ / 16f);
	}

	public static void moveBackFromPivot(GeoBone bone, MatrixStack matrices) {
		matrices.translate(-bone.rotationPointX / 16f, -bone.rotationPointY / 16f, -bone.rotationPointZ / 16f);
	}

	public static void rotate(GeoBone bone, MatrixStack matrices) {
		if (bone.getRotationZ() != 0) matrices.multiply(radial(POSITIVE_Z, bone.getRotationZ()));
		if (bone.getRotationY() != 0) matrices.multiply(radial(POSITIVE_Y, bone.getRotationY()));
		if (bone.getRotationX() != 0) matrices.multiply(radial(POSITIVE_X, bone.getRotationX()));
	}

	public static void scale(GeoBone bone, MatrixStack matrices) {
		matrices.scale(bone.getScaleX(), bone.getScaleY(), bone.getScaleZ());
	}

	public static void moveToPivot(GeoCube cube, MatrixStack matrices) {
		matrices.translate(cube.pivot.x / 16f, cube.pivot.y / 16f, cube.pivot.z / 16f);
	}

	public static void moveBackFromPivot(GeoCube cube, MatrixStack matrices) {
		matrices.translate(-cube.pivot.x / 16f, -cube.pivot.y / 16f, -cube.pivot.z / 16f);
	}

	public static void rotate(GeoCube cube, MatrixStack matrices) {
		if (cube.rotation.z != 0) matrices.multiply(radial(POSITIVE_Z, cube.rotation.z));
		if (cube.rotation.y != 0) matrices.multiply(radial(POSITIVE_Y, cube.rotation.y));
		if (cube.rotation.x != 0) matrices.multiply(radial(POSITIVE_X, cube.rotation.x));
	}

	private static Quaternionf radial(Vector3f axis, float radians) {
		float s = (float) Math.sin(radians / 2f);
		return new Quaternionf(axis.x() * s, axis.y() * s, axis.z() * s, (float) Math.cos(radians / 2f));
	}
}
