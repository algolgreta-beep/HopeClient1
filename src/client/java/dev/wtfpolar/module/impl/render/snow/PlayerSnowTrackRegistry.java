package dev.wtfpolar.module.impl.render.snow;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

public final class PlayerSnowTrackRegistry {
    private final Consumer<SnowFootprint> footprintSink;
    private final Map<UUID, PlayerSnowTrackState> playerSnowTrackStatesByUuid = new HashMap<>();

    public PlayerSnowTrackRegistry(Consumer<SnowFootprint> footprintSink) {
        this.footprintSink = footprintSink;
    }

    public void updatePlayer(UUID var1, double var2, double var4, double var6, double var8, boolean var10, long var11) {
        PlayerSnowTrackState var13 = this.playerSnowTrackStatesByUuid.computeIfAbsent(var1, var1x -> new PlayerSnowTrackState(this.footprintSink));
        var13.lastSeenAt = var11;
        var13.snowFootstepTracker.update(var2, var4, var6, var8, var10, var11);
    }

    public void removeUnseen(long var1) {
        this.playerSnowTrackStatesByUuid.values().removeIf(var2 -> var2.lastSeenAt != var1);
    }

    public void clear() {
        this.playerSnowTrackStatesByUuid.clear();
    }
}