package dev.wtfpolar.module.impl.render.snow;

import java.util.function.Consumer;

public final class PlayerSnowTrackState {
    public final SnowFootstepTracker snowFootstepTracker;
    public long lastSeenAt;

    public PlayerSnowTrackState(Consumer<SnowFootprint> var1) {
        this.snowFootstepTracker = new SnowFootstepTracker(var1);
    }
}