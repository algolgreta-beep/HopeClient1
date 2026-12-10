package dev.wtfpolar.gui.anim;

public final class Spring {
    public float value;
    public float target;
    public float velocity;

    private final float stiffness;
    private final float damping;

    public Spring(float initial, float stiffness, float damping) {
        this.value = initial;
        this.target = initial;
        this.stiffness = stiffness;
        this.damping = damping;
    }

    public static Spring bouncy(float v) {
        return new Spring(v, 340f, 19f);
    }

    public static Spring smooth(float v) {
        return new Spring(v, 260f, 32f);
    }

    public static Spring snappy(float v) {
        return new Spring(v, 560f, 42f);
    }

    public void set(float v) {
        value = v;
        target = v;
        velocity = 0f;
    }

    public void update(float dt) {
        float remaining = Math.min(dt, 0.1f);
        while (remaining > 0f) {
            float h = Math.min(remaining, 1f / 240f);
            float accel = stiffness * (target - value) - damping * velocity;
            velocity += accel * h;
            value += velocity * h;
            remaining -= h;
        }
    }

    public boolean settled() {
        return Math.abs(target - value) < 0.0005f && Math.abs(velocity) < 0.005f;
    }
}
