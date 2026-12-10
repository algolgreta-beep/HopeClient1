package dev.wtfpolar.module.impl.render.snow;

import java.lang.System.Logger;
import java.lang.System.Logger.Level;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CancellationException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.entity.PositionInterpolator;
import org.joml.Matrix4f;

public final class SnowTerrainRenderer implements AutoCloseable {
    private static final Logger logger = System.getLogger(SnowTerrainRenderer.class.getName());
    private final SnowTerrainSampler snowTerrainSampler = new SnowTerrainSampler();
    private final SnowTerrainGpuRenderer snowTerrainGpuRenderer = new SnowTerrainGpuRenderer();
    private final Map<Long, SnowTerrainTileState> snowTerrainTileStatesByLongKey = new HashMap<>();
    private final List<SnowFootprint> snowFootprints = new ArrayList<>();
    private final PlayerSnowTrackRegistry playerSnowTrackRegistry = new PlayerSnowTrackRegistry(this::addFootprint);
    private ClientWorld world;
    private ExecutorService executor;
    private Future<SnowTerrainMesh> meshFuture;
    private SnowTerrainTileState snowTerrainTileState;
    private int pendingContentHash;
    private long pendingRevision;
    private long lastGameTime = Long.MIN_VALUE;
    private long lastTileScanNanos;
    private long nextMeshNanos;
    private int cameraTileX = Integer.MIN_VALUE;
    private int cameraTileZ = Integer.MIN_VALUE;
    private int viewRadius;
    private float snowThickness = Float.NaN;
    private float noiseStrength = Float.NaN;
    private boolean driftsEnabled;
    private Vec3d lastCameraPosition;

    public void render(
        MinecraftClient var1,
        Matrix4f projectionMatrix,
        Matrix4f viewMatrix,
        boolean var2,
        boolean var3,
        boolean driftsEnabled,
        float var5,
        float var6,
        int var7,
        float var8,
        float var9,
        float var10,
        float var11,
        float var12
    ) {
        if (!var2 || var5 <= 0.001F || var1.world == null || var1.player == null) {
            this.close();
        } else if (var1.gameRenderer != null && var1.gameRenderer.getCamera() != null) {
            Camera camera = var1.gameRenderer.getCamera();
            Vec3d var13 = camera.getCameraPos();
            if (this.world != var1.world || this.lastCameraPosition != null && this.lastCameraPosition.squaredDistanceTo(var13) > 16384.0) {
                this.close();
            }

            this.world = var1.world;
            this.lastCameraPosition = var13;
            float var14 = 0.035F + var5 * 0.26F;
            float var15 = Math.max(0.05F, Math.min(1.5F, var6));
            if (var14 != this.snowThickness || var15 != this.noiseStrength || driftsEnabled != this.driftsEnabled) {
                this.cancelMesh();
                this.snowThickness = var14;
                this.noiseStrength = var15;
                this.driftsEnabled = driftsEnabled;

                for (SnowTerrainTileState var17 : this.snowTerrainTileStatesByLongKey.values()) {
                    var17.revision = var17.revision - ~1L - 1L;
                }

                this.nextMeshNanos = 0L;
            }

            long var19 = this.world.getTime();
            if (!var1.isPaused() && var19 != this.lastGameTime) {
                this.updateFootprints(var1, var3, var19);
                this.lastGameTime = var19;
            }

            int var18 = Math.max(24, Math.min(64, var1.options.getViewDistance().getValue() * 16));
            this.updateTiles(var13, var18);
            this.collectMesh();
            if (this.meshFuture == null && !var1.isPaused() && System.nanoTime() >= this.nextMeshNanos) {
                this.scheduleMesh(var13);
            }

            this.snowTerrainGpuRenderer.draw(var1.getFramebuffer(), projectionMatrix, viewMatrix, var13, var7, var8, var9, var10, var11, var12, var18);
        }
    }

    private void updateTiles(Vec3d var1, int viewRadius) {
        byte var3 = 8;
        int var4 = Math.floorDiv((int)Math.floor(var1.x), var3);
        int var5 = Math.floorDiv((int)Math.floor(var1.z), var3);
        long var6 = System.nanoTime();
        if (var4 != this.cameraTileX || var5 != this.cameraTileZ || viewRadius != this.viewRadius || var6 + ~this.lastTileScanNanos + 1L >= 250000000L) {
            this.cameraTileX = var4;
            this.cameraTileZ = var5;
            this.viewRadius = viewRadius;
            this.lastTileScanNanos = var6;
            this.nextMeshNanos = 0L;
            int var8 = (viewRadius - ~var3 - 1 + ~1 + 1) / var3;
            Iterator var9 = this.snowTerrainTileStatesByLongKey.values().iterator();

            while (var9.hasNext()) {
                SnowTerrainTileState var10 = (SnowTerrainTileState)var9.next();
                if (Math.abs(var10.originX / var3 + ~var4 + 1) > var8
                    || Math.abs(var10.originZ / var3 + ~var5 + 1) > var8
                    || !this.world.getChunkManager().isChunkLoaded(var10.originX >> 4, var10.originZ >> 4)) {
                    if (this.snowTerrainTileState == var10) {
                        this.cancelMesh();
                    }

                    this.snowTerrainGpuRenderer.remove(var10.key);
                    var9.remove();
                }
            }

            for (int var22 = var5 + ~var8 + 1; var22 <= var5 - ~var8 - 1; var22++) {
                for (int var11 = var4 + ~var8 + 1; var11 <= var4 - ~var8 - 1; var11++) {
                    if ((var11 + ~var4 + 1) * (var11 + ~var4 + 1) - ~((var22 + ~var5 + 1) * (var22 + ~var5 + 1)) - 1 <= (var8 - ~1 - 1) * (var8 - ~1 - 1)
                        && this.world.getChunkManager().isChunkLoaded(var11 * var3 >> 4, var22 * var3 >> 4)) {
                        long var12 = this.tileKey(var11, var22);
                        SnowTerrainTileState var14 = this.snowTerrainTileStatesByLongKey.get(var12);
                        double var15 = var11 * var3 - ~4 - 1 - var1.x;
                        double var17 = var22 * var3 - ~4 - 1 - var1.z;
                        double var19 = var15 * var15 + var17 * var17;
                        if (var14 == null) {
                            this.snowTerrainTileStatesByLongKey.put(var12, new SnowTerrainTileState(var12, var11 * var3, var22 * var3, var19 > 784.0 ? 0.02F : 0.006F));
                        } else {
                            float var21 = var19 < 576.0 ? 0.006F : (var19 > 1024.0 ? 0.02F : var14.meshTolerance);
                            if (var21 != var14.meshTolerance) {
                                var14.meshTolerance = var21;
                                var14.revision = var14.revision - ~1L - 1L;
                            }
                        }
                    }
                }
            }
        }
    }

    private void scheduleMesh(Vec3d var1) {
        long var2 = System.nanoTime();
        SnowTerrainTileState var4 = null;
        double var5 = Double.POSITIVE_INFINITY;

        for (SnowTerrainTileState var8 : this.snowTerrainTileStatesByLongKey.values()) {
            double var9 = var8.originX - ~4 - 1 - var1.x;
            double var11 = var8.originZ - ~4 - 1 - var1.z;
            double var13 = var9 * var9 + var11 * var11;
            if (var8.revision != var8.uploadedRevision) {
                var13 -= 1000000.0;
            } else {
                if (var2 + ~var8.sampledAtNanos + 1L <= 5000000000L) {
                    continue;
                }

                var13 += 1000000L + ~Math.min(100000L, (var2 + ~var8.sampledAtNanos + 1L) / 1000000L) + 1L;
            }

            if (var13 < var5) {
                var5 = var13;
                var4 = var8;
            }
        }

        if (var4 == null) {
            this.nextMeshNanos = var2 - ~50000000L - 1L;
        } else {
            SnowTerrainHeightTile var15 = var4.snowTerrainHeightTile;
            if (var15 == null || var2 + ~var4.sampledAtNanos + 1L >= 5000000000L) {
                var15 = this.snowTerrainSampler.sample(this.world, var4.originX, var4.originZ);
                var4.snowTerrainHeightTile = var15;
                var4.sampledAtNanos = var2;
            }

            if (var4.revision == var4.uploadedRevision && var4.uploadedContentHash == var15.getContentHash()) {
                this.nextMeshNanos = var2 - ~50000000L - 1L;
            } else {
                SnowTerrainHeightTile var16 = var15;
                List var17 = this.snowFootprints.stream().filter(var1x -> var1x.intersectsTile(var16.getOriginX(), var16.getOriginZ(), 8)).toList();
                if (this.executor == null) {
                    this.executor = Executors.newSingleThreadExecutor(var0 -> {
                        Thread var1x = new Thread(var0, "Apple Snow Terrain");
                        var1x.setDaemon(true);
                        return var1x;
                    });
                }

                float var10 = this.snowThickness;
                float var18 = this.noiseStrength;
                float var12 = var4.meshTolerance;
                boolean var20 = this.driftsEnabled;
                this.snowTerrainTileState = var4;
                this.pendingRevision = var4.revision;
                this.pendingContentHash = var15.getContentHash();
                this.meshFuture = this.executor.submit(() -> new SnowTerrainMesher(var16, var10, var18, var17, var12, var20).build());
            }
        }
    }

    private void collectMesh() {
        if (this.meshFuture != null && this.meshFuture.isDone()) {
            try {
                SnowTerrainMesh var1 = this.meshFuture.get();
                if (this.snowTerrainTileStatesByLongKey.get(this.snowTerrainTileState.key) == this.snowTerrainTileState) {
                    this.snowTerrainGpuRenderer.upload(this.snowTerrainTileState.key, var1);
                    this.snowTerrainTileState.uploadedRevision = this.pendingRevision;
                    this.snowTerrainTileState.uploadedContentHash = this.pendingContentHash;
                }
            } catch (CancellationException var7) {
            } catch (InterruptedException var8) {
                Thread.currentThread().interrupt();
            } catch (ExecutionException var9) {
                this.snowTerrainTileState.uploadedRevision = this.pendingRevision;
                logger.log(Level.WARNING, "Snow terrain mesh failed", var9.getCause());
            } finally {
                this.meshFuture = null;
                this.snowTerrainTileState = null;
            }
        }
    }

    private void updateFootprints(MinecraftClient var1, boolean var2, long var3) {
        Iterator var5 = this.snowFootprints.iterator();

        while (var5.hasNext()) {
            SnowFootprint var6 = (SnowFootprint)var5.next();
            if (var3 + ~var6.getCreatedAtTick() + 1L >= 1800L || !(this.lastCameraPosition.squaredDistanceTo(var6.getX(), var6.getY(), var6.getZ()) < 10000.0)) {
                this.invalidateFootprintTiles(var6);
                var5.remove();
            }
        }

        this.trackPlayer(var1.player, true, var3);
        if (var2) {
            for (PlayerEntity var7 : this.world.getPlayers()) {
                if (var7 != var1.player) {
                    this.trackPlayer(var7, false, var3);
                }
            }
        }

        this.playerSnowTrackRegistry.removeUnseen(var3);
    }

    private void trackPlayer(PlayerEntity var1, boolean var2, long var3) {
        if (var1.isAlive()
            && !var1.isSpectator()
            && !var1.getAbilities().flying
            && !var1.isGliding()
            && !var1.isClimbing()
            && !var1.isTouchingWater()
            && !var1.isInLava()) {
            PositionInterpolator var5 = var2 ? null : var1.getInterpolator();
            Vec3d var6 = var5 == null ? var1.getEntityPos() : var5.getLerpedPos();
            if (var2 || !(this.lastCameraPosition.squaredDistanceTo(var6) > 4096.0)) {
                BlockPos var7 = BlockPos.ofFloored(var6);
                if (this.world.isChunkLoaded(var7) && this.world.isSkyVisible(var7)) {
                    float var8 = (float)(var5 == null ? var1.getYaw() : (double)var5.getLerpedYaw());
                    this.playerSnowTrackRegistry
                        .updatePlayer(var1.getUuid(), var6.x, var6.y, var6.z, Math.toRadians(var8), var1.isOnGround(), var3);
                }
            }
        }
    }

    private void addFootprint(SnowFootprint var1) {
        this.snowFootprints.add(var1);
        this.invalidateFootprintTiles(var1);
        if (this.snowFootprints.size() > 256) {
            this.invalidateFootprintTiles(this.snowFootprints.removeFirst());
        }
    }

    private void invalidateFootprintTiles(SnowFootprint var1) {
        this.nextMeshNanos = 0L;

        for (SnowTerrainTileState var3 : this.snowTerrainTileStatesByLongKey.values()) {
            if (var1.intersectsTile(var3.originX, var3.originZ, 8)) {
                var3.revision = var3.revision - ~1L - 1L;
            }
        }
    }

    private long tileKey(int var1, int var2) {
        return (long)var1 << 32 | var2 & 4294967295L;
    }

    private void cancelMesh() {
        if (this.meshFuture != null) {
            this.meshFuture.cancel(true);
        }

        this.meshFuture = null;
        this.snowTerrainTileState = null;
    }

    @Override
    public void close() {
        this.cancelMesh();
        if (this.executor != null) {
            this.executor.shutdownNow();
        }

        this.executor = null;
        this.snowTerrainGpuRenderer.close();
        this.snowTerrainTileStatesByLongKey.clear();
        this.snowFootprints.clear();
        this.world = null;
        this.playerSnowTrackRegistry.clear();
        this.lastCameraPosition = null;
        this.lastGameTime = Long.MIN_VALUE;
        this.cameraTileX = Integer.MIN_VALUE;
        this.cameraTileZ = Integer.MIN_VALUE;
        this.lastTileScanNanos = 0L;
        this.viewRadius = 0;
        this.nextMeshNanos = 0L;
        this.snowThickness = Float.NaN;
        this.noiseStrength = Float.NaN;
        this.driftsEnabled = false;
    }
}