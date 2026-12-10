package dev.wtfpolar.cosmetic;

public enum ModelPosition {
	FREE, BODY, HEAD, ABOVE_HEAD, RIGHT_ARM, LEFT_ARM, RIGHT_LEG, LEFT_LEG;

	public static ModelPosition byOrdinal(int i) {
		return i >= 0 && i < values().length ? values()[i] : BODY;
	}
}
