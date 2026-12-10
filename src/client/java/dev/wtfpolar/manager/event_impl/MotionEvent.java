package dev.wtfpolar.manager.event_impl;

import dev.wtfpolar.manager.events.CancellableEvent;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

@Getter
@Setter
@Accessors(fluent = true)
@AllArgsConstructor
public class MotionEvent extends CancellableEvent {
    private double x, y, z, yaw, pitch;
    private boolean ground;

    public void setYaw(double yaw) {
        this.yaw = yaw;
    }

    public void setPitch(double pitch) {
        this.pitch = pitch;
    }
}
