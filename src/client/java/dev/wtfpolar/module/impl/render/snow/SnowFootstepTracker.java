package dev.wtfpolar.module.impl.render.snow;

import java.util.function.Consumer;

public final class SnowFootstepTracker {
    private final Consumer<SnowFootprint> footprintSink;
    private SnowTrackPoint lastPosition;
    private SnowTrackPoint lastStepPosition;
    private boolean wasAirborne;
    private boolean nextMirroredFoot;

    public SnowFootstepTracker(Consumer<SnowFootprint> footprintSink) {
        this.footprintSink = footprintSink;
    }

    public void update(double var1, double var3, double var5, double var7, boolean var9, long var10) {
        SnowTrackPoint var12 = new SnowTrackPoint(var1, var3, var5);
        if (this.lastPosition != null && this.lastPosition.distanceSquared(var12) > 16.0) {
            this.reset();
        }

        this.lastPosition = var12;
        if (!var9) {
            this.wasAirborne = true;
            this.lastStepPosition = null;
        } else if (this.wasAirborne) {
            this.wasAirborne = false;
            this.lastStepPosition = var12;
            this.emitFootprint(var12, var7, true, var10);
            this.emitFootprint(var12, var7, false, var10);
        } else if (this.lastStepPosition == null) {
            this.lastStepPosition = var12;
        } else if (!(this.lastStepPosition.distanceSquared(var12) < 0.36)) {
            this.emitFootprint(var12, var7, this.nextMirroredFoot, var10);
            this.nextMirroredFoot = !this.nextMirroredFoot;
            this.lastStepPosition = var12;
        }
    }

    void reset() {
        this.lastPosition = null;
        this.lastStepPosition = null;
        this.wasAirborne = false;
        this.nextMirroredFoot = false;
    }

    private void emitFootprint(SnowTrackPoint var1, double var2, boolean var4, long var5) {
        double var7 = var4 ? 0.14 : -0.14;
        double var9 = var2 + (var4 ? 0.1 : -0.1);
        this.footprintSink.accept(new SnowFootprint(var1.x() + Math.cos(var2) * var7, var1.y() - 0.08, var1.z() + Math.sin(var2) * var7, var9, var4, var5));
    }
}