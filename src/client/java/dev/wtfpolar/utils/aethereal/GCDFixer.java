package dev.wtfpolar.utils.aethereal;

import dev.wtfpolar.utils.annotation.IMinecraft;

public final class GCDFixer implements IMinecraft {
    private GCDFixer() {
    }

    public static float getFixRotate(float delta) {
        float gcd = getGCDValue();
        if (gcd <= 0.0F) return delta;
        return Math.round(delta / gcd) * gcd;
    }

    public static float getGCDValue() {
        return (float) (getGCD() * 0.15D);
    }

    public static float getGCD() {
        if (mc.options == null) return 0.005F;
        double sensitivity = (Double) mc.options.getMouseSensitivity().getValue();
        double mouseFactor = sensitivity * 0.6000000238418579D + 0.20000000298023224D;
        return (float) (mouseFactor * mouseFactor * mouseFactor * 8.0D);
    }

    public static float getDeltaMouse(float delta) {
        float gcd = getGCDValue();
        if (gcd <= 0.0F) return delta;
        return Math.round(delta / gcd);
    }
}
