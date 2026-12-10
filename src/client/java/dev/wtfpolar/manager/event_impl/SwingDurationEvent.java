package dev.wtfpolar.manager.event_impl;

import dev.wtfpolar.manager.events.CancellableEvent;

public class SwingDurationEvent extends CancellableEvent {
    private float animation = 6.0F;

    public float getAnimation() {
        return animation;
    }

    public float setAnimation(float animation) {
        this.animation = animation;
        return animation;
    }
}
