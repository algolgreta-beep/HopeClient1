package dev.wtfpolar.module.impl.render.snow;

public final class SnowTerrainTileState {
    public final long key;
    public final int originX;
    public final int originZ;
    public long revision;
    public long uploadedRevision = -1L;
    public long sampledAtNanos;
    public int uploadedContentHash;
    public SnowTerrainHeightTile snowTerrainHeightTile;
    public float meshTolerance;

    public SnowTerrainTileState(long key, int originX, int originZ, float meshTolerance) {
        this.key = key;
        this.originX = originX;
        this.originZ = originZ;
        this.meshTolerance = meshTolerance;
    }
}