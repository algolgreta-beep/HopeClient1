package dev.wtfpolar.module.impl.render;

import net.minecraft.block.BlockRenderType;
import net.minecraft.block.BlockState;
import net.minecraft.block.StairsBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.function.BooleanBiFunction;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;
import net.minecraft.util.shape.VoxelShapes;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Vector3f;


import java.util.Arrays;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

public class SnowCoverMesh {

    private static final float SURFACE_LIFT = 0.005F;
    private static final int TREE_DETAIL_RADIUS = 28;
    private static final int WALL_DETAIL_RADIUS = 22;
    private static final int MAX_EXTRA_QUADS = 16384;
    private static final int MAX_SIDE_FROST = 24576;
    private static final int MAX_ICICLES = 4096;

    private final BlockPos.Mutable scanPos = new BlockPos.Mutable();
    private final BlockPos.Mutable neighborPos = new BlockPos.Mutable();
    private final Map<BlockState, Float> topCache = new HashMap<>();

    private final Map<Long, Float> prevColSurface = new HashMap<>();
    private final Map<Long, Long> newBlockAppearMs = new HashMap<>();

    private float[] surface = new float[0];
    private float[] treeGroundSurf = new float[0];
    private float[] light = new float[0];
    private byte[] cellFlags = new byte[0];
    private byte[] cellLodSize = new byte[0];
    private long[] cellNewStartMs = new long[0];
    private float[] driftGrid = new float[0];
    private float[] lightGrid = new float[0];

    private int span = 0;
    private int radius = -1;
    private int originX = Integer.MIN_VALUE;
    private int originZ = Integer.MIN_VALUE;
    private long lastScanTime = 0L;

    private int extraCount = 0;
    private float[] exX1 = new float[1024];
    private float[] exZ1 = new float[1024];
    private float[] exX2 = new float[1024];
    private float[] exZ2 = new float[1024];
    private float[] exSurfY = new float[1024];
    private float[] exLight = new float[1024];
    private float[] exDrift = new float[1024];
    private float[] exPNW = new float[1024];
    private float[] exPSW = new float[1024];
    private float[] exPSE = new float[1024];
    private float[] exPNE = new float[1024];
    private byte[] exEdgeMask = new byte[1024];

    private int sideFrostCount = 0;
    private float[] sfX1 = new float[1024];
    private float[] sfZ1 = new float[1024];
    private float[] sfX2 = new float[1024];
    private float[] sfZ2 = new float[1024];
    private float[] sfTopY = new float[1024];
    private float[] sfBotY = new float[1024];
    private float[] sfLight = new float[1024];
    private float[] sfNx = new float[1024];
    private float[] sfNz = new float[1024];
    private byte[] sfIsLeaf = new byte[1024];

    private int icicleCount = 0;
    private float[] icCx = new float[512];
    private float[] icCz = new float[512];
    private float[] icTopY = new float[512];
    private float[] icHalfW = new float[512];
    private float[] icLen = new float[512];
    private float[] icLight = new float[512];

    public void reset() {
        this.topCache.clear();
        this.prevColSurface.clear();
        this.newBlockAppearMs.clear();
        this.radius = -1;
        this.originX = Integer.MIN_VALUE;
        this.originZ = Integer.MIN_VALUE;
        this.span = 0;
        this.lastScanTime = 0L;
        this.extraCount = 0;
        this.sideFrostCount = 0;
        this.icicleCount = 0;
    }

    private static long packXZ(int x, int z) {
        return (((long) x) << 32) ^ (z & 0xFFFFFFFFL);
    }

    private static long packXYZ(int x, int y, int z) {
        return (((long) (x & 0x3FFFFFF)) << 38) | (((long) (z & 0x3FFFFFF)) << 12) | (y & 0xFFFL);
    }

    public boolean hasSnowAt(double wx, double wz, double expectedY) {
        if (this.span <= 0 || this.radius <= 0) return false;
        int colX = MathHelper.floor(wx);
        int colZ = MathHelper.floor(wz);
        int lx = colX - this.originX + this.radius;
        int lz = colZ - this.originZ + this.radius;
        if (lx >= 0 && lx < this.span && lz >= 0 && lz < this.span) {
            int idx = lx * this.span + lz;
            if ((this.cellFlags[idx] & 1) != 0 && Math.abs(this.surface[idx] - expectedY) < 1.25) {
                return true;
            }
        }
        for (int i = 0; i < extraCount; i++) {
            if (wx >= exX1[i] && wx <= exX2[i] && wz >= exZ1[i] && wz <= exZ2[i]
                    && Math.abs(exSurfY[i] - expectedY) < 1.25) {
                return true;
            }
        }
        return false;
    }

    public boolean hasVisualSnowCover(double wx, double wz, float localProg) {
        if (localProg >= 0.86F) return true;
        if (localProg < 0.36F) return false;
        float n1 = smoothNoise((float) wx * 0.30F, (float) wz * 0.30F);
        float n2 = smoothNoise((float) wx * 0.62F + 17.0F, (float) wz * 0.62F + 17.0F);
        float field = n1 * 0.72F + n2 * 0.28F;
        float depth = localProg * 1.42F - (1.0F - field) * 0.88F;
        return depth > 0.16F;
    }

    public float getLocalProgressAt(double wx, double wz, float globalProgress, float coverTimeSec) {
        int colX = MathHelper.floor(wx);
        int colZ = MathHelper.floor(wz);
        if (this.span > 0 && this.radius > 0) {
            int lx = colX - this.originX + this.radius;
            int lz = colZ - this.originZ + this.radius;
            if (lx >= 0 && lx < this.span && lz >= 0 && lz < this.span) {
                int idx = lx * this.span + lz;
                if ((this.cellFlags[idx] & 4) != 0) {
                    long elapsedMs = Math.max(0L, System.currentTimeMillis() - this.cellNewStartMs[idx]);
                    float blockProg = elapsedMs / Math.max(1000.0F, coverTimeSec * 1000.0F);
                    return Math.min(globalProgress, blockProg);
                }
            }
        }
        return globalProgress;
    }

    public float getSnowTopAt(double wx, double wz, double expectedY, float progress, float maxDepth) {
        float buildProg = MathHelper.clamp((progress - 0.16F) / 0.84F, 0.0F, 1.0F);
        float buildup = maxDepth * buildProg * buildProg * (3.0F - 2.0F * buildProg);
        float drift = cornerDrift((float) wx, (float) wz);

        if (this.span > 0 && this.radius > 0) {
            int colX = MathHelper.floor(wx);
            int colZ = MathHelper.floor(wz);
            int lx = colX - this.originX + this.radius;
            int lz = colZ - this.originZ + this.radius;
            if (lx >= 0 && lx < this.span && lz >= 0 && lz < this.span) {
                int idx = lx * this.span + lz;
                if ((this.cellFlags[idx] & 1) != 0 && Math.abs(this.surface[idx] - expectedY) < 1.25) {
                    return this.surface[idx] + SURFACE_LIFT + buildup * drift;
                }
            }
        }
        return (float) expectedY + SURFACE_LIFT + buildup * drift * 0.75F;
    }

    private void addExtraQuad(float x1, float z1, float x2, float z2, float surfY, float lightVal, float driftVal, int edgeMask) {
        addExtraQuad(x1, z1, x2, z2, surfY, lightVal, driftVal, edgeMask, 1.0F, 1.0F, 1.0F, 1.0F);
    }

    private void addExtraQuad(float x1, float z1, float x2, float z2, float surfY, float lightVal, float driftVal, int edgeMask,
                              float pNW, float pSW, float pSE, float pNE) {
        if (extraCount >= MAX_EXTRA_QUADS) return;
        if (extraCount >= exX1.length) {
            int nl = exX1.length * 2;
            exX1 = Arrays.copyOf(exX1, nl);
            exZ1 = Arrays.copyOf(exZ1, nl);
            exX2 = Arrays.copyOf(exX2, nl);
            exZ2 = Arrays.copyOf(exZ2, nl);
            exSurfY = Arrays.copyOf(exSurfY, nl);
            exLight = Arrays.copyOf(exLight, nl);
            exDrift = Arrays.copyOf(exDrift, nl);
            exPNW = Arrays.copyOf(exPNW, nl);
            exPSW = Arrays.copyOf(exPSW, nl);
            exPSE = Arrays.copyOf(exPSE, nl);
            exPNE = Arrays.copyOf(exPNE, nl);
            exEdgeMask = Arrays.copyOf(exEdgeMask, nl);
        }
        int i = extraCount++;
        exX1[i] = x1;
        exZ1[i] = z1;
        exX2[i] = x2;
        exZ2[i] = z2;
        exSurfY[i] = surfY;
        exLight[i] = lightVal;
        exDrift[i] = driftVal;
        exPNW[i] = pNW;
        exPSW[i] = pSW;
        exPSE[i] = pSE;
        exPNE[i] = pNE;
        exEdgeMask[i] = (byte) edgeMask;
    }

    private void addSideFrost(float x1, float z1, float x2, float z2, float topY, float botY,
                              float lightVal, float nx, float nz, boolean isLeaf) {
        if (sideFrostCount >= MAX_SIDE_FROST) return;
        if (sideFrostCount >= sfX1.length) {
            int nl = sfX1.length * 2;
            sfX1 = Arrays.copyOf(sfX1, nl);
            sfZ1 = Arrays.copyOf(sfZ1, nl);
            sfX2 = Arrays.copyOf(sfX2, nl);
            sfZ2 = Arrays.copyOf(sfZ2, nl);
            sfTopY = Arrays.copyOf(sfTopY, nl);
            sfBotY = Arrays.copyOf(sfBotY, nl);
            sfLight = Arrays.copyOf(sfLight, nl);
            sfNx = Arrays.copyOf(sfNx, nl);
            sfNz = Arrays.copyOf(sfNz, nl);
            sfIsLeaf = Arrays.copyOf(sfIsLeaf, nl);
        }
        int i = sideFrostCount++;
        sfX1[i] = x1;
        sfZ1[i] = z1;
        sfX2[i] = x2;
        sfZ2[i] = z2;
        sfTopY[i] = topY;
        sfBotY[i] = botY;
        sfLight[i] = lightVal;
        sfNx[i] = nx;
        sfNz[i] = nz;
        sfIsLeaf[i] = (byte) (isLeaf ? 1 : 0);
    }

    private void addIcicle3D(float cx, float cz, float topY, float halfW, float len, float lightVal) {
        if (icicleCount >= MAX_ICICLES) return;
        if (icicleCount >= icCx.length) {
            int nl = icCx.length * 2;
            icCx = Arrays.copyOf(icCx, nl);
            icCz = Arrays.copyOf(icCz, nl);
            icTopY = Arrays.copyOf(icTopY, nl);
            icHalfW = Arrays.copyOf(icHalfW, nl);
            icLen = Arrays.copyOf(icLen, nl);
            icLight = Arrays.copyOf(icLight, nl);
        }
        int i = icicleCount++;
        icCx[i] = cx;
        icCz[i] = cz;
        icTopY[i] = topY;
        icHalfW[i] = halfW;
        icLen[i] = len;
        icLight[i] = lightVal;
    }

    private void rescan(ClientWorld world, Vec3d camPos, int rad, boolean scanTrees, boolean scanIcicles,
                        boolean fullBright, float globalProgress, float coverTimeSec,
                        float windDirX, float windDirZ, float windStrength) {
        int ox = MathHelper.floor(camPos.x);
        int oz = MathHelper.floor(camPos.z);
        long now = System.currentTimeMillis();
        long interval = rad > 64 ? 500L : 350L;

        if (rad == this.radius && Math.abs(ox - this.originX) < 2 && Math.abs(oz - this.originZ) < 2
                && (now - this.lastScanTime) < interval) {
            return;
        }

        boolean hadPrevScan = this.radius > 0;
        this.radius = rad;
        this.originX = ox;
        this.originZ = oz;
        this.lastScanTime = now;
        this.span = rad * 2 + 1;
        int total = span * span;
        int vSpan = span + 1;
        int vTotal = vSpan * vSpan;

        if (this.surface.length < total) {
            this.surface = new float[total];
            this.treeGroundSurf = new float[total];
            this.light = new float[total];
            this.cellFlags = new byte[total];
            this.cellLodSize = new byte[total];
            this.cellNewStartMs = new long[total];
        }
        if (this.driftGrid.length < vTotal) {
            this.driftGrid = new float[vTotal];
            this.lightGrid = new float[vTotal];
        }

        Arrays.fill(this.surface, 0, total, Float.NaN);
        Arrays.fill(this.treeGroundSurf, 0, total, Float.NaN);
        Arrays.fill(this.cellFlags, 0, total, (byte) 0);
        Arrays.fill(this.cellLodSize, 0, total, (byte) 1);
        this.extraCount = 0;
        this.sideFrostCount = 0;
        this.icicleCount = 0;

        long expireMs = (long) Math.max(2000.0F, coverTimeSec * 1000.0F) + 2000L;
        if (!newBlockAppearMs.isEmpty()) {
            Iterator<Map.Entry<Long, Long>> it = newBlockAppearMs.entrySet().iterator();
            while (it.hasNext()) {
                if (now - it.next().getValue() > expireMs) {
                    it.remove();
                }
            }
        }
        if (prevColSurface.size() > 75000) {
            prevColSurface.clear();
        }

        for (int vx = 0; vx <= span; vx++) {
            float wx = (ox - rad) + vx;
            int row = vx * vSpan;
            for (int vz = 0; vz <= span; vz++) {
                float wz = (oz - rad) + vz;
                this.driftGrid[row + vz] = cornerDrift(wx, wz);
            }
        }

        int radSq = rad * rad;
        int detailRad = Math.min(rad, TREE_DETAIL_RADIUS);
        int detailRadSq = detailRad * detailRad;
        int wallRadSq = Math.min(rad, WALL_DETAIL_RADIUS) * Math.min(rad, WALL_DETAIL_RADIUS);
        int minY = world.getBottomY();
        int lastChunkX = Integer.MIN_VALUE;
        int lastChunkZ = Integer.MIN_VALUE;
        WorldChunk currentChunk = null;
        float skyFactor = MathHelper.clamp(1.0F - (world.getAmbientDarkness() / 15.0F), 0.40F, 1.0F);

        for (int dx = -rad; dx <= rad; dx++) {
            for (int dz = -rad; dz <= rad; dz++) {
                int distSq = dx * dx + dz * dz;
                if (distSq > radSq) continue;

                int colX = ox + dx;
                int colZ = oz + dz;
                int cx = colX >> 4;
                int cz = colZ >> 4;

                if (cx != lastChunkX || cz != lastChunkZ) {
                    lastChunkX = cx;
                    lastChunkZ = cz;
                    currentChunk = world.getChunkManager().getWorldChunk(cx, cz);
                }
                if (currentChunk == null) continue;

                int topY = currentChunk.sampleHeightmap(Heightmap.Type.MOTION_BLOCKING, colX & 15, colZ & 15) + 1;
                if (topY <= minY) continue;

                scanPos.set(colX, topY - 1, colZ);
                BlockState surfaceState = world.getBlockState(scanPos);
                if (!surfaceState.getFluidState().isEmpty()) continue;
                scanPos.set(colX, topY - 2, colZ);
                if (!world.getFluidState(scanPos).isEmpty()) continue;

                boolean inDetail = distSq <= detailRadSq;
                int targetY = -1;
                float h = Float.NaN;
                boolean hitStairs = false;
                BlockState hitState = null;

                for (int cy = topY; cy > minY && cy >= topY - 4; cy--) {
                    scanPos.set(colX, cy - 1, colZ);
                    if (!world.getFluidState(scanPos).isEmpty() || !world.getFluidState(scanPos.up()).isEmpty()) {
                        break;
                    }
                    BlockState state = world.getBlockState(scanPos);
                    if (inDetail && state.getBlock() instanceof StairsBlock) {
                        targetY = cy;
                        hitStairs = true;
                        hitState = state;
                        h = 1.0F;
                        break;
                    }
                    float sh = computeSupportTop(world, scanPos, state);
                    if (!Float.isNaN(sh)) {
                        targetY = cy;
                        h = sh;
                        hitState = state;
                        break;
                    }
                    if (state.getFluidState().isEmpty() && state.isOpaque() && state.getRenderType() == BlockRenderType.MODEL) {
                        break;
                    }
                }

                if (targetY == -1 || Float.isNaN(h)) continue;

                scanPos.set(colX, targetY, colZ);
                int skyLight = world.getLightLevel(LightType.SKY, scanPos);
                if (skyLight == 0) continue;

                float lightVal = computeEffectiveLight(world, scanPos, skyLight, skyFactor, fullBright);
                float surfY = (targetY - 1) + h;

                long xzKey = packXZ(colX, colZ);
                long blockKey = packXYZ(colX, targetY - 1, colZ);
                if (hadPrevScan && distSq <= 576 && globalProgress > 0.12F) {
                    Float oldSurf = prevColSurface.get(xzKey);
                    if (oldSurf != null && Math.abs(surfY - oldSurf) > 0.25F) {
                        newBlockAppearMs.putIfAbsent(blockKey, now);
                    }
                }
                if (distSq <= 900) {
                    prevColSurface.put(xzKey, surfY);
                }

                if (inDetail && distSq <= wallRadSq) {
                    for (int gy = topY; gy >= targetY; gy--) {
                        scanPos.set(colX, gy, colZ);
                        BlockState gs = world.getBlockState(scanPos);
                        if (!gs.isAir() && gs.getFluidState().isEmpty() && gs.isReplaceable()
                                && gs.getRenderType() == BlockRenderType.MODEL
                                && gs.getCollisionShape(world, scanPos).isEmpty()) {
                            VoxelShape gShape = gs.getOutlineShape(world, scanPos);
                            if (!gShape.isEmpty()) {
                                float gMaxY = (float) gShape.getMax(Direction.Axis.Y);
                                if (gMaxY >= 0.35F && gMaxY <= 1.0F) {
                                    float gTop = gy + gMaxY;
                                    float gBot = gy + gMaxY * 0.22F;
                                    addSideFrost(colX + 0.15F, colZ + 0.15F, colX + 0.85F, colZ + 0.85F, gTop, gBot, lightVal, 0.7F, 0.7F, true);
                                    addSideFrost(colX + 0.15F, colZ + 0.85F, colX + 0.85F, colZ + 0.15F, gTop, gBot, lightVal, -0.7F, 0.7F, true);
                                }
                            }
                        }
                    }
                }

                if (hitStairs && hitState != null) {
                    scanPos.set(colX, targetY - 1, colZ);
                    VoxelShape stairShape = hitState.getOutlineShape(world, scanPos);
                    List<Box> boxes = stairShape.getBoundingBoxes();
                    float d = cornerDrift(colX + 0.5F, colZ + 0.5F) * 0.85F;
                    for (Box b : boxes) {
                        double area = (b.maxX - b.minX) * (b.maxZ - b.minZ);
                        if (area >= 0.18) {
                            addExtraQuad(
                                    colX + (float) b.minX, colZ + (float) b.minZ,
                                    colX + (float) b.maxX, colZ + (float) b.maxZ,
                                    (targetY - 1) + (float) b.maxY, lightVal, d, 15
                            );
                        }
                    }
                } else {
                    int idx = (dx + rad) * span + (dz + rad);
                    this.surface[idx] = surfY;
                    this.light[idx] = lightVal;
                    byte flags = 1;
                    Long appearTime = newBlockAppearMs.get(blockKey);
                    if (appearTime != null) {
                        flags |= 4;
                        this.cellNewStartMs[idx] = appearTime;
                    }
                    this.cellFlags[idx] = flags;
                }

                if (scanTrees && inDetail && hitState != null && (hitState.isIn(BlockTags.LEAVES) || hitState.isIn(BlockTags.LOGS))) {
                    scanTreeColumn(world, colX, colZ, dx, dz, targetY - 1, minY, skyFactor, fullBright, lightVal, windDirX, windDirZ, windStrength);
                } else if (distSq <= wallRadSq && hitState != null && hitState.isOpaqueFullCube()) {
                    emitBlockSideFrost(world, colX, targetY - 1, colZ, lightVal);
                }
            }
        }

        for (int vx = 0; vx <= span; vx++) {
            int row = vx * vSpan;
            for (int vz = 0; vz <= span; vz++) {
                if (fullBright) {
                    this.lightGrid[row + vz] = 1.0F;
                    continue;
                }
                float sum = 0.0F;
                int cnt = 0;
                for (int ox2 = -1; ox2 <= 0; ox2++) {
                    int cx = vx + ox2;
                    if (cx < 0 || cx >= span) continue;
                    for (int oz2 = -1; oz2 <= 0; oz2++) {
                        int cz = vz + oz2;
                        if (cz < 0 || cz >= span) continue;
                        int cIdx = cx * span + cz;
                        if ((this.cellFlags[cIdx] & 1) != 0) {
                            sum += this.light[cIdx];
                            cnt++;
                        }
                    }
                }
                this.lightGrid[row + vz] = cnt > 0 ? (sum / cnt) : 0.45F;
            }
        }
        if (!fullBright) {
            smoothLightGrid(vSpan);
        }

        if (rad > 48) {
            buildFarLodMerges(rad);
        }

        if (scanIcicles) {
            buildIcicles(Math.min(rad, 24));
        }
    }

    private void smoothLightGrid(int vSpan) {
        int rad = this.radius;
        int blurLim = Math.min(rad - 1, 48);
        if (blurLim < 2) return;
        for (int vx = rad - blurLim; vx <= rad + blurLim; vx++) {
            int row = vx * vSpan;
            for (int vz = rad - blurLim; vz <= rad + blurLim; vz++) {
                float c = this.lightGrid[row + vz];
                float avg = (c * 2.0F
                        + this.lightGrid[(vx - 1) * vSpan + vz]
                        + this.lightGrid[(vx + 1) * vSpan + vz]
                        + this.lightGrid[row + (vz - 1)]
                        + this.lightGrid[row + (vz + 1)]) / 6.0F;
                this.lightGrid[row + vz] = avg;
            }
        }
    }

    private void buildFarLodMerges(int rad) {
        int lod1DistSq = 46 * 46;
        int lod2DistSq = 82 * 82;
        for (int lx = 0; lx < span - 1; lx++) {
            int dx = lx - rad;
            for (int lz = 0; lz < span - 1; lz++) {
                int idx = lx * span + lz;
                if (this.cellFlags[idx] != 1) continue;
                int dz = lz - rad;
                int distSq = dx * dx + dz * dz;
                if (distSq < lod1DistSq) continue;

                int size = distSq >= lod2DistSq ? 3 : 2;
                if (lx + size > span || lz + size > span) continue;

                float baseSurf = this.surface[idx];
                boolean uniform = true;
                for (int ox = 0; ox < size && uniform; ox++) {
                    for (int oz = 0; oz < size; oz++) {
                        int nIdx = (lx + ox) * span + (lz + oz);
                        if (this.cellFlags[nIdx] != 1 || Math.abs(this.surface[nIdx] - baseSurf) > 0.04F) {
                            uniform = false;
                            break;
                        }
                    }
                }
                if (uniform) {
                    this.cellLodSize[idx] = (byte) size;
                    for (int ox = 0; ox < size; ox++) {
                        for (int oz = 0; oz < size; oz++) {
                            if (ox == 0 && oz == 0) continue;
                            int nIdx = (lx + ox) * span + (lz + oz);
                            this.cellFlags[nIdx] |= 2;
                        }
                    }
                }
            }
        }
    }

    private void scanTreeColumn(ClientWorld world, int colX, int colZ, int dx, int dz, int startBlockY, int minY,
                                float skyFactor, boolean fullBright, float topLight,
                                float windDirX, float windDirZ, float windStrength) {
        scanPos.set(colX, startBlockY, colZ);
        BlockState firstState = world.getBlockState(scanPos);
        if (firstState.isIn(BlockTags.LEAVES)) {
            emitLeafSidesForBlock(world, colX, startBlockY, colZ, topLight);
        }

        boolean foundGround = false;
        for (int by = startBlockY - 1; by >= minY && by >= startBlockY - 14; by--) {
            scanPos.set(colX, by, colZ);
            if (!world.getFluidState(scanPos).isEmpty()) break;
            BlockState st = world.getBlockState(scanPos);
            if (st.isAir()) continue;

            if (st.isIn(BlockTags.LEAVES)) {
                float leafBias = lattice3(colX, by, colZ);
                neighborPos.set(colX, by + 1, colZ);
                BlockState above = world.getBlockState(neighborPos);
                if (!above.isOpaqueFullCube() && !above.isIn(BlockTags.LEAVES) && leafBias > 0.22F) {
                    int sky = world.getLightLevel(LightType.SKY, neighborPos);
                    if (sky >= 3) {
                        float lv = computeEffectiveLight(world, neighborPos, sky, skyFactor, fullBright);
                        addExtraQuad(colX, colZ, colX + 1.0F, colZ + 1.0F, by + 1.0F, lv, 0.35F + 0.35F * leafBias, 2);
                    }
                }
                int skyS = world.getLightLevel(LightType.SKY, scanPos);
                float lvS = computeEffectiveLight(world, scanPos, skyS, skyFactor, fullBright);
                emitLeafSidesForBlock(world, colX, by, colZ, lvS);
                continue;
            }

            if (st.isIn(BlockTags.LOGS)) continue;

            if (!foundGround) {
                float sh = computeSupportTop(world, scanPos, st);
                if (!Float.isNaN(sh)) {
                    neighborPos.set(colX, by + 1, colZ);
                    int sky = world.getLightLevel(LightType.SKY, neighborPos);
                    if (sky >= 2) {
                        float pNW = computeCanopyOpenCorner(world, colX, colZ, by, windDirX, windDirZ, windStrength);
                        float pSW = computeCanopyOpenCorner(world, colX, colZ + 1, by, windDirX, windDirZ, windStrength);
                        float pSE = computeCanopyOpenCorner(world, colX + 1, colZ + 1, by, windDirX, windDirZ, windStrength);
                        float pNE = computeCanopyOpenCorner(world, colX + 1, colZ, by, windDirX, windDirZ, windStrength);
                        if (Math.max(Math.max(pNW, pSW), Math.max(pSE, pNE)) > 0.08F) {
                            float surfY = by + sh;
                            int idx = (dx + this.radius) * this.span + (dz + this.radius);
                            if (idx >= 0 && idx < this.treeGroundSurf.length) {
                                this.treeGroundSurf[idx] = surfY;
                            }
                            float lv = computeEffectiveLight(world, neighborPos, sky, skyFactor, fullBright);
                            float drift = cornerDrift(colX + 0.5F, colZ + 0.5F);
                            addExtraQuad(colX, colZ, colX + 1.0F, colZ + 1.0F, surfY, lv, drift, 3, pNW, pSW, pSE, pNE);
                        }
                    }
                }
                foundGround = true;
                break;
            }
        }
    }

    private float computeCanopyOpenCorner(ClientWorld world, int cornerX, int cornerZ, int groundBlockY,
                                          float windDirX, float windDirZ, float windStrength) {
        boolean touchesOpen = false;
        for (int ox = -1; ox <= 0; ox++) {
            for (int oz = -1; oz <= 0; oz++) {
                int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, cornerX + ox, cornerZ + oz);
                if (topY <= groundBlockY + 2) {
                    touchesOpen = true;
                    break;
                }
            }
            if (touchesOpen) break;
        }
        if (touchesOpen) {
            return 0.96F;
        }

        float best = 0.0F;
        float reach = 1.45F + windStrength * 1.95F;
        for (int ox = -3; ox <= 2; ox++) {
            for (int oz = -3; oz <= 2; oz++) {
                float cx = ox + 0.5F;
                float cz = oz + 0.5F;
                float distSq = cx * cx + cz * cz;
                if (distSq > reach * reach || distSq < 0.01F) continue;
                int topY = world.getTopY(Heightmap.Type.MOTION_BLOCKING, cornerX + ox, cornerZ + oz);
                if (topY <= groundBlockY + 2) {
                    float dist = MathHelper.sqrt(distSq);
                    float base = MathHelper.clamp(1.0F - dist / reach, 0.0F, 1.0F);
                    float windDot = (-cx * windDirX - cz * windDirZ) / dist;
                    float windMul = 1.0F + Math.max(0.0F, windDot) * windStrength * 0.85F - Math.max(0.0F, -windDot) * windStrength * 0.35F;
                    float jitter = (smoothNoise(cornerX * 0.72F + 5.1F, cornerZ * 0.72F - 3.7F) - 0.5F) * 0.24F;
                    float score = MathHelper.clamp(base * windMul * 0.82F + jitter, 0.0F, 0.92F);
                    if (score > best) best = score;
                }
            }
        }
        return best;
    }

    private void emitLeafSidesForBlock(ClientWorld world, int colX, int by, int colZ, float lightVal) {
        float yTop = by + 1.0F;
        float yBot = by;
        if (!isSideOccluding(world, colX - 1, by, colZ, true)) {
            addSideFrost(colX - 0.004F, colZ, colX - 0.004F, colZ + 1.0F, yTop, yBot, lightVal, -1.0F, 0.0F, true);
        }
        if (!isSideOccluding(world, colX + 1, by, colZ, true)) {
            addSideFrost(colX + 1.004F, colZ + 1.0F, colX + 1.004F, colZ, yTop, yBot, lightVal, 1.0F, 0.0F, true);
        }
        if (!isSideOccluding(world, colX, by, colZ - 1, true)) {
            addSideFrost(colX + 1.0F, colZ - 0.004F, colX, colZ - 0.004F, yTop, yBot, lightVal, 0.0F, -1.0F, true);
        }
        if (!isSideOccluding(world, colX, by, colZ + 1, true)) {
            addSideFrost(colX, colZ + 1.004F, colX + 1.0F, colZ + 1.004F, yTop, yBot, lightVal, 0.0F, 1.0F, true);
        }
    }

    private void emitBlockSideFrost(ClientWorld world, int colX, int by, int colZ, float lightVal) {
        float yTop = by + 1.0F;
        float yBot = by + 0.15F;
        if (!isSideOccluding(world, colX - 1, by, colZ, false)) {
            addSideFrost(colX - 0.004F, colZ, colX - 0.004F, colZ + 1.0F, yTop, yBot, lightVal, -1.0F, 0.0F, false);
        }
        if (!isSideOccluding(world, colX + 1, by, colZ, false)) {
            addSideFrost(colX + 1.004F, colZ + 1.0F, colX + 1.004F, colZ, yTop, yBot, lightVal, 1.0F, 0.0F, false);
        }
        if (!isSideOccluding(world, colX, by, colZ - 1, false)) {
            addSideFrost(colX + 1.0F, colZ - 0.004F, colX, colZ - 0.004F, yTop, yBot, lightVal, 0.0F, -1.0F, false);
        }
        if (!isSideOccluding(world, colX, by, colZ + 1, false)) {
            addSideFrost(colX, colZ + 1.004F, colX + 1.0F, colZ + 1.004F, yTop, yBot, lightVal, 0.0F, 1.0F, false);
        }
    }

    private boolean isSideOccluding(ClientWorld world, int x, int y, int z, boolean treatLeavesSolid) {
        neighborPos.set(x, y, z);
        BlockState st = world.getBlockState(neighborPos);
        if (!st.getFluidState().isEmpty()) return true;
        return st.isOpaqueFullCube() || (treatLeavesSolid && st.isIn(BlockTags.LEAVES));
    }

    private void buildIcicles(int detailRad) {
        int rad = this.radius;
        for (int dx = -detailRad; dx <= detailRad; dx++) {
            int lx = dx + rad;
            int colX = originX + dx;
            for (int dz = -detailRad; dz <= detailRad; dz++) {
                int lz = dz + rad;
                int idx = lx * span + lz;
                if ((this.cellFlags[idx] & 1) == 0 || (this.cellFlags[idx] & 4) != 0) continue;

                float s = this.surface[idx];
                int colZ = originZ + dz;
                float lv = this.light[idx];

                checkEdgeIcicles(lx - 1, lz, s, colX, colZ, 0, lv);
                checkEdgeIcicles(lx + 1, lz, s, colX, colZ, 1, lv);
                checkEdgeIcicles(lx, lz - 1, s, colX, colZ, 2, lv);
                checkEdgeIcicles(lx, lz + 1, s, colX, colZ, 3, lv);
            }
        }
    }

    private void checkEdgeIcicles(int nLx, int nLz, float selfY, int colX, int colZ, int dir, float lightVal) {
        if (nLx < 0 || nLx >= span || nLz < 0 || nLz >= span) return;
        int nIdx = nLx * span + nLz;
        if ((this.cellFlags[nIdx] & 1) != 0 && (selfY - this.surface[nIdx]) < 0.92F) return;

        float h0 = lattice(colX * 7 + dir * 31, colZ * 11 - dir * 17);
        if (h0 > 0.34F) return;

        int count = h0 < 0.11F ? 2 : 1;
        for (int k = 0; k < count; k++) {
            float posAlong = 0.22F + lattice(colX + k * 53 + dir * 13, colZ - k * 29) * 0.56F;
            float halfW = 0.020F + lattice(colX * 3 + k, colZ * 5 + dir) * 0.012F;
            float len = 0.12F + lattice(colX + dir * 41, colZ + k * 97) * 0.16F;
            float outOff = 0.008F;

            if (dir == 0) {
                addIcicle3D(colX - outOff, colZ + posAlong, selfY, halfW, len, lightVal);
            } else if (dir == 1) {
                addIcicle3D(colX + 1.0F + outOff, colZ + posAlong, selfY, halfW, len, lightVal);
            } else if (dir == 2) {
                addIcicle3D(colX + posAlong, colZ - outOff, selfY, halfW, len, lightVal);
            } else {
                addIcicle3D(colX + posAlong, colZ + 1.0F + outOff, selfY, halfW, len, lightVal);
            }
        }
    }

    private static float computeEffectiveLight(ClientWorld world, BlockPos pos, int skyLight, float skyFactor, boolean fullBright) {
        if (fullBright) return 1.0F;
        int blockLight = world.getLightLevel(LightType.BLOCK, pos);
        float blockGlow = blockLight <= 1 ? 0.0F : (float) Math.pow(blockLight / 15.0F, 1.35) * 15.0F;
        float effSkyLight = skyLight * skyFactor;
        float effLightLevel = Math.max(blockGlow, effSkyLight);
        return MathHelper.clamp(effLightLevel / 15.0F, 0.0F, 1.0F);
    }

    private static boolean isBrightActive() { 
        MinecraftClient mc = MinecraftClient.getInstance();
        return mc.player != null && mc.player.hasStatusEffect(net.minecraft.entity.effect.StatusEffects.NIGHT_VISION);
    }

    private float computeSupportTop(ClientWorld world, BlockPos pos, BlockState state) {
        Float cached = topCache.get(state);
        if (cached != null) return cached;
        float h = calcSupportTop(world, pos, state);
        topCache.put(state, h);
        return h;
    }

    private float calcSupportTop(ClientWorld world, BlockPos pos, BlockState state) {
        if (state.isAir()) return Float.NaN;
        if (!state.getFluidState().isEmpty()) return Float.NaN;
        if (state.getRenderType() == BlockRenderType.INVISIBLE) return Float.NaN;

        VoxelShape shape = state.getOutlineShape(world, pos);
        if (shape.isEmpty()) return Float.NaN;

        double maxH = shape.getMax(Direction.Axis.Y);
        if (maxH > 1.0) return Float.NaN;

        VoxelShape topSlice = VoxelShapes.cuboid(0.0, Math.max(0.0, maxH - 0.001), 0.0, 1.0, maxH, 1.0);
        if (VoxelShapes.matchesAnywhere(topSlice, shape, BooleanBiFunction.ONLY_FIRST)) {
            return Float.NaN;
        }

        return (float) maxH;
    }

    private boolean isSameLevelNeighbor(int lx, int lz, float selfSurf) {
        if (lx < 0 || lx >= span || lz < 0 || lz >= span) return false;
        int idx = lx * span + lz;
        return (this.cellFlags[idx] & 1) != 0 && Math.abs(this.surface[idx] - selfSurf) < 0.08F;
    }

    private boolean isSameLevelNeighborOrTree(int lx, int lz, float selfSurf) {
        if (lx < 0 || lx >= span || lz < 0 || lz >= span) return false;
        int idx = lx * span + lz;
        if ((this.cellFlags[idx] & 1) != 0 && Math.abs(this.surface[idx] - selfSurf) < 0.08F) {
            return true;
        }
        float tg = this.treeGroundSurf[idx];
        return !Float.isNaN(tg) && Math.abs(tg - selfSurf) < 0.08F;
    }

    private static float cornerDrift(float wx, float wz) {
        return 0.65F + 0.65F * smoothNoise(wx * 0.18F, wz * 0.18F);
    }

    public void render(MatrixStack matrices, VertexConsumer consumer, Camera camera, Vec3d camPos,
                       ClientWorld world, int rad, float globalProgress, float coverTimeSec, float maxDepth, float opacity,
                       boolean enableTrees, boolean enableIcicles, boolean enableParallax,
                       float windDirX, float windDirZ, float windStrength) {
        if (globalProgress <= 0.001F) return;

        boolean fb = isBrightActive();
        rescan(world, camPos, rad, enableTrees, enableIcicles, fb, globalProgress, coverTimeSec, windDirX, windDirZ, windStrength);
        if (this.span == 0) return;

        Vector3f fwdVec = new Vector3f(0.0F, 0.0F, -1.0F).rotate(camera.getRotation());
        float camFwdX = fwdVec.x();
        float camFwdZ = fwdVec.z();
        float hLen = MathHelper.sqrt(camFwdX * camFwdX + camFwdZ * camFwdZ);
        if (hLen > 0.01F) {
            camFwdX /= hLen;
            camFwdZ /= hLen;
        } else {
            camFwdX = 0.0F;
            camFwdZ = 0.0F;
        }
        boolean doConeCull = hLen > 0.20F;

        float globalBuild = MathHelper.clamp((globalProgress - 0.16F) / 0.84F, 0.0F, 1.0F);
        float globalBuildup = maxDepth * globalBuild * globalBuild * (3.0F - 2.0F * globalBuild);

        MatrixStack.Entry entry = matrices.peek();
        int gGlobalProg = MathHelper.clamp(Math.round(globalProgress * 255.0F), 0, 255);
        float fadeStart = rad * 0.65F;
        float fadeRange = Math.max(1.0F, rad - fadeStart);
        int bTopMat = enableParallax ? 255 : 248;

        int bSideNS = 236;
        int bSideEW = 210;

        float camX = (float) camPos.x;
        float camY = (float) camPos.y;
        float camZ = (float) camPos.z;
        int vSpan = span + 1;
        long nowMs = System.currentTimeMillis();
        float coverMs = Math.max(1000.0F, coverTimeSec * 1000.0F);
        float radSqF = rad * (float) rad;
        float detailEdgeSq = 44.0F * 44.0F;

        for (int dx = -rad; dx <= rad; dx++) {
            int lx = dx + rad;
            int colX = originX + dx;
            float baseX1 = colX - camX;

            for (int dz = -rad; dz <= rad; dz++) {
                int lz = dz + rad;
                int idx = lx * span + lz;
                byte flags = this.cellFlags[idx];
                if ((flags & 1) == 0 || (flags & 2) != 0) continue;

                int lodSize = this.cellLodSize[idx];
                int colZ = originZ + dz;
                float baseZ1 = colZ - camZ;
                float midX = baseX1 + lodSize * 0.5F;
                float midZ = baseZ1 + lodSize * 0.5F;

                float distSq = midX * midX + midZ * midZ;
                if (distSq > radSqF) continue;

                if (doConeCull && distSq > 25.0F) {
                    float dot = midX * camFwdX + midZ * camFwdZ;
                    if (dot < 0.0F && dot * dot > distSq * 0.14F) continue;
                }

                float dist = MathHelper.sqrt(distSq);
                float edgeFade = 1.0F - MathHelper.clamp((dist - fadeStart) / fadeRange, 0.0F, 1.0F);
                if (edgeFade <= 0.0F) continue;

                float prog = globalProgress;
                float buildup = globalBuildup;
                int gProg = gGlobalProg;
                if ((flags & 4) != 0) {
                    float localP = Math.min(globalProgress, Math.max(0L, nowMs - this.cellNewStartMs[idx]) / coverMs);
                    if (localP <= 0.015F) continue;
                    prog = localP;
                    float lb = MathHelper.clamp((localP - 0.16F) / 0.84F, 0.0F, 1.0F);
                    buildup = maxDepth * lb * lb * (3.0F - 2.0F * lb);
                    gProg = MathHelper.clamp(Math.round(localP * 255.0F), 0, 255);
                }

                int aAlpha = MathHelper.clamp(Math.round(opacity * edgeFade * 255.0F), 0, 255);
                int rNW = fb ? 255 : MathHelper.clamp(Math.round(this.lightGrid[lx * vSpan + lz] * 255.0F), 0, 255);
                int rSW = fb ? 255 : MathHelper.clamp(Math.round(this.lightGrid[lx * vSpan + (lz + lodSize)] * 255.0F), 0, 255);
                int rSE = fb ? 255 : MathHelper.clamp(Math.round(this.lightGrid[(lx + lodSize) * vSpan + (lz + lodSize)] * 255.0F), 0, 255);
                int rNE = fb ? 255 : MathHelper.clamp(Math.round(this.lightGrid[(lx + lodSize) * vSpan + lz] * 255.0F), 0, 255);
                int rLight = (rNW + rSW + rSE + rNE) >> 2;

                float surfY = this.surface[idx];
                float baseCamY = surfY + SURFACE_LIFT - camY;

                float dNW = this.driftGrid[lx * vSpan + lz];
                float dSW = this.driftGrid[lx * vSpan + (lz + lodSize)];
                float dSE = this.driftGrid[(lx + lodSize) * vSpan + (lz + lodSize)];
                float dNE = this.driftGrid[(lx + lodSize) * vSpan + lz];

                float yNW = baseCamY + buildup * dNW;
                float ySW = baseCamY + buildup * dSW;
                float ySE = baseCamY + buildup * dSE;
                float yNE = baseCamY + buildup * dNE;

                float x1 = baseX1;
                float x2 = baseX1 + lodSize;
                float z1 = baseZ1;
                float z2 = baseZ1 + lodSize;

                boolean doEdges = lodSize == 1 && distSq <= detailEdgeSq;
                if (!doEdges) {
                    consumer.vertex(entry, x1, yNW, z1).texture(colX, colZ).color(rNW, gProg, bTopMat, aAlpha);
                    consumer.vertex(entry, x1, ySW, z2).texture(colX, colZ + lodSize).color(rSW, gProg, bTopMat, aAlpha);
                    consumer.vertex(entry, x2, ySE, z2).texture(colX + lodSize, colZ + lodSize).color(rSE, gProg, bTopMat, aAlpha);
                    consumer.vertex(entry, x2, yNE, z1).texture(colX + lodSize, colZ).color(rNE, gProg, bTopMat, aAlpha);
                    continue;
                }

                boolean openW = !isSameLevelNeighborOrTree(lx - 1, lz, surfY);
                boolean openE = !isSameLevelNeighborOrTree(lx + 1, lz, surfY);
                boolean openN = !isSameLevelNeighborOrTree(lx, lz - 1, surfY);
                boolean openS = !isSameLevelNeighborOrTree(lx, lz + 1, surfY);

                boolean emitBevels = prog >= 0.20F && buildup > 0.008F;
                float bInset = emitBevels ? Math.min(0.145F, buildup * 0.85F) : 0.0F;
                float bHug = emitBevels ? Math.min(0.022F, buildup * 0.14F) : 0.0F;

                float tx1 = openW ? (x1 + bInset) : x1;
                float tx2 = openE ? (x2 - bInset) : x2;
                float tz1 = openN ? (z1 + bInset) : z1;
                float tz2 = openS ? (z2 - bInset) : z2;

                consumer.vertex(entry, tx1, yNW, tz1).texture(tx1 + camX, tz1 + camZ).color(rNW, gProg, bTopMat, aAlpha);
                consumer.vertex(entry, tx1, ySW, tz2).texture(tx1 + camX, tz2 + camZ).color(rSW, gProg, bTopMat, aAlpha);
                consumer.vertex(entry, tx2, ySE, tz2).texture(tx2 + camX, tz2 + camZ).color(rSE, gProg, bTopMat, aAlpha);
                consumer.vertex(entry, tx2, yNE, tz1).texture(tx2 + camX, tz1 + camZ).color(rNE, gProg, bTopMat, aAlpha);

                if (emitBevels && (openW || openE || openN || openS)) {
                    float ox1 = openW ? (x1 - bHug) : x1;
                    float ox2 = openE ? (x2 + bHug) : x2;
                    float oz1 = openN ? (z1 - bHug) : z1;
                    float oz2 = openS ? (z2 + bHug) : z2;

                    if (openW) {
                        emitWeldedBevel(consumer, entry, tx1, tz1, tx1, tz2, ox1, oz1, ox1, oz2,
                                yNW, ySW, baseCamY, prog, colZ, colZ + 1.0F, rNW, rSW, gProg, aAlpha);
                    }
                    if (openE) {
                        emitWeldedBevel(consumer, entry, tx2, tz2, tx2, tz1, ox2, oz2, ox2, oz1,
                                ySE, yNE, baseCamY, prog, colZ + 1.0F, colZ, rSE, rNE, gProg, aAlpha);
                    }
                    if (openN) {
                        emitWeldedBevel(consumer, entry, tx2, tz1, tx1, tz1, ox2, oz1, ox1, oz1,
                                yNE, yNW, baseCamY, prog, colX + 1.0F, colX, rNE, rNW, gProg, aAlpha);
                    }
                    if (openS) {
                        emitWeldedBevel(consumer, entry, tx1, tz2, tx2, tz2, ox1, oz2, ox2, oz2,
                                ySW, ySE, baseCamY, prog, colX, colX + 1.0F, rSW, rSE, gProg, aAlpha);
                    }
                }
            }
        }

        if (extraCount > 0) {
            for (int i = 0; i < extraCount; i++) {
                float pNW = exPNW[i];
                float pSW = exPSW[i];
                float pSE = exPSE[i];
                float pNE = exPNE[i];
                float maxP = Math.max(Math.max(pNW, pSW), Math.max(pSE, pNE));
                if (globalProgress * maxP <= 0.14F) continue;

                float x1 = exX1[i] - camX;
                float z1 = exZ1[i] - camZ;
                float x2 = exX2[i] - camX;
                float z2 = exZ2[i] - camZ;
                float midX = (x1 + x2) * 0.5F;
                float midZ = (z1 + z2) * 0.5F;
                float distSq = midX * midX + midZ * midZ;
                if (distSq > radSqF) continue;
                if (doConeCull && distSq > 25.0F) {
                    float dot = midX * camFwdX + midZ * camFwdZ;
                    if (dot < 0.0F && dot * dot > distSq * 0.14F) continue;
                }

                float dist = MathHelper.sqrt(distSq);
                float edgeFade = 1.0F - MathHelper.clamp((dist - fadeStart) / fadeRange, 0.0F, 1.0F);
                int aAlpha = MathHelper.clamp(Math.round(opacity * edgeFade * 255.0F), 0, 255);
                if (aAlpha <= 2) continue;

                int rLight = fb ? 255 : MathHelper.clamp(Math.round(exLight[i] * 255.0F), 0, 255);
                float baseY = exSurfY[i] + SURFACE_LIFT - camY;
                byte mask = exEdgeMask[i];

                if (mask == 3) {
                    float progNW = globalProgress * pNW;
                    float progSW = globalProgress * pSW;
                    float progSE = globalProgress * pSE;
                    float progNE = globalProgress * pNE;
                    float yNW = baseY + globalBuildup * cornerDrift(exX1[i], exZ1[i]) * (pNW > 0.90F ? 1.0F : pNW * 0.45F);
                    float ySW = baseY + globalBuildup * cornerDrift(exX1[i], exZ2[i]) * (pSW > 0.90F ? 1.0F : pSW * 0.45F);
                    float ySE = baseY + globalBuildup * cornerDrift(exX2[i], exZ2[i]) * (pSE > 0.90F ? 1.0F : pSE * 0.45F);
                    float yNE = baseY + globalBuildup * cornerDrift(exX2[i], exZ1[i]) * (pNE > 0.90F ? 1.0F : pNE * 0.45F);

                    int gNW = MathHelper.clamp(Math.round(progNW * 255.0F), 0, 255);
                    int gSW = MathHelper.clamp(Math.round(progSW * 255.0F), 0, 255);
                    int gSE = MathHelper.clamp(Math.round(progSE * 255.0F), 0, 255);
                    int gNE = MathHelper.clamp(Math.round(progNE * 255.0F), 0, 255);

                    consumer.vertex(entry, x1, yNW, z1).texture(exX1[i], exZ1[i]).color(rLight, gNW, 247, aAlpha);
                    consumer.vertex(entry, x1, ySW, z2).texture(exX1[i], exZ2[i]).color(rLight, gSW, 247, aAlpha);
                    consumer.vertex(entry, x2, ySE, z2).texture(exX2[i], exZ2[i]).color(rLight, gSE, 247, aAlpha);
                    consumer.vertex(entry, x2, yNE, z1).texture(exX2[i], exZ1[i]).color(rLight, gNE, 247, aAlpha);
                } else {
                    float y = baseY + globalBuildup * exDrift[i];
                    int matTop = mask == 2 ? 246 : bTopMat;
                    consumer.vertex(entry, x1, y, z1).texture(exX1[i], exZ1[i]).color(rLight, gGlobalProg, matTop, aAlpha);
                    consumer.vertex(entry, x1, y, z2).texture(exX1[i], exZ2[i]).color(rLight, gGlobalProg, matTop, aAlpha);
                    consumer.vertex(entry, x2, y, z2).texture(exX2[i], exZ2[i]).color(rLight, gGlobalProg, matTop, aAlpha);
                    consumer.vertex(entry, x2, y, z1).texture(exX2[i], exZ1[i]).color(rLight, gGlobalProg, matTop, aAlpha);
                }
            }
        }

        if (sideFrostCount > 0 && globalProgress > 0.14F) {
            float treeDetailSq = TREE_DETAIL_RADIUS * TREE_DETAIL_RADIUS;
            for (int i = 0; i < sideFrostCount; i++) {
                boolean isLeaf = sfIsLeaf[i] != 0;
                if (isLeaf && !enableTrees) continue;
                if (!isLeaf && windStrength < 0.15F) continue;

                float windFacing = -(sfNx[i] * windDirX + sfNz[i] * windDirZ);
                float windFactor = MathHelper.clamp(0.5F + windFacing * windStrength * 0.85F, 0.05F, 1.0F);
                if (!isLeaf && windFacing * windStrength < 0.10F) continue;

                float x1 = sfX1[i] - camX;
                float z1 = sfZ1[i] - camZ;
                float x2 = sfX2[i] - camX;
                float z2 = sfZ2[i] - camZ;
                float midX = (x1 + x2) * 0.5F;
                float midZ = (z1 + z2) * 0.5F;
                float distSq = midX * midX + midZ * midZ;
                if (distSq > treeDetailSq) continue;
                if (doConeCull && distSq > 16.0F) {
                    float dot = midX * camFwdX + midZ * camFwdZ;
                    if (dot < 0.0F && dot * dot > distSq * 0.14F) continue;
                }

                float dist = MathHelper.sqrt(distSq);
                float edgeFade = 1.0F - MathHelper.clamp((dist - TREE_DETAIL_RADIUS * 0.72F) / (TREE_DETAIL_RADIUS * 0.28F), 0.0F, 1.0F);
                int aAlpha = MathHelper.clamp(Math.round(opacity * edgeFade * 255.0F), 0, 255);
                if (aAlpha <= 2) continue;

                int rLight = fb ? 255 : MathHelper.clamp(Math.round(sfLight[i] * 255.0F), 0, 255);
                float sideLit = Math.abs(sfNz[i]) > 0.5F ? 0.85F : 0.45F;
                float matVal = MathHelper.clamp(windFactor * 0.70F + sideLit * 0.30F, 0.0F, 1.0F);
                int bMat = 65 + Math.round(matVal * 52.0F);

                float yTop = sfTopY[i] - camY;
                float yBot = sfBotY[i] - camY;
                float u1 = Math.abs(sfX2[i] - sfX1[i]) > 0.05F ? sfX1[i] : sfZ1[i];
                float u2 = Math.abs(sfX2[i] - sfX1[i]) > 0.05F ? sfX2[i] : sfZ2[i];

                consumer.vertex(entry, x1, yBot, z1).texture(u1, 1.0F).color(rLight, gGlobalProg, bMat, aAlpha);
                consumer.vertex(entry, x1, yTop, z1).texture(u1, 0.0F).color(rLight, gGlobalProg, bMat, aAlpha);
                consumer.vertex(entry, x2, yTop, z2).texture(u2, 0.0F).color(rLight, gGlobalProg, bMat, aAlpha);
                consumer.vertex(entry, x2, yBot, z2).texture(u2, 1.0F).color(rLight, gGlobalProg, bMat, aAlpha);
            }
        }

        float icicleProg = MathHelper.clamp((globalProgress - 0.24F) / 0.76F, 0.0F, 1.0F);
        if (enableIcicles && icicleCount > 0 && icicleProg > 0.02F) {
            float icDetailSq = 24.0F * 24.0F;
            for (int i = 0; i < icicleCount; i++) {
                float cx = icCx[i] - camX;
                float cz = icCz[i] - camZ;
                float distSq = cx * cx + cz * cz;
                if (distSq > icDetailSq) continue;
                if (doConeCull && distSq > 16.0F) {
                    float dot = cx * camFwdX + cz * camFwdZ;
                    if (dot < 0.0F && dot * dot > distSq * 0.14F) continue;
                }

                float dist = MathHelper.sqrt(distSq);
                float edgeFade = 1.0F - MathHelper.clamp((dist - 17.0F) / 7.0F, 0.0F, 1.0F);
                int aAlpha = MathHelper.clamp(Math.round(opacity * edgeFade * 255.0F), 0, 255);
                if (aAlpha <= 2) continue;

                int rLight = fb ? 255 : MathHelper.clamp(Math.round(icLight[i] * 255.0F), 0, 255);
                float len = icLen[i] * icicleProg;
                float hwTop = icHalfW[i];
                float hwBot = hwTop * 0.22F;
                float yTop = icTopY[i] + SURFACE_LIFT + Math.min(0.035F, globalBuildup * 0.28F) - camY;
                float yBot = icTopY[i] - len - camY;

                emitIcicleFace(consumer, entry, cx - hwTop, cz - hwTop, cx - hwTop, cz + hwTop,
                        cx - hwBot, cz - hwBot, cx - hwBot, cz + hwBot, yTop, yBot, rLight, gGlobalProg, 28, aAlpha);
                emitIcicleFace(consumer, entry, cx + hwTop, cz + hwTop, cx + hwTop, cz - hwTop,
                        cx + hwBot, cz + hwBot, cx + hwBot, cz - hwBot, yTop, yBot, rLight, gGlobalProg, 38, aAlpha);
                emitIcicleFace(consumer, entry, cx + hwTop, cz - hwTop, cx - hwTop, cz - hwTop,
                        cx + hwBot, cz - hwBot, cx - hwBot, cz - hwBot, yTop, yBot, rLight, gGlobalProg, 54, aAlpha);
                emitIcicleFace(consumer, entry, cx - hwTop, cz + hwTop, cx + hwTop, cz + hwTop,
                        cx - hwBot, cz + hwBot, cx + hwBot, cz + hwBot, yTop, yBot, rLight, gGlobalProg, 60, aAlpha);
            }
        }
    }

    private void emitIcicleFace(VertexConsumer consumer, MatrixStack.Entry entry,
                                float tx1, float tz1, float tx2, float tz2,
                                float bx1, float bz1, float bx2, float bz2,
                                float yTop, float yBot,
                                int rLight, int gProg, int bMat, int aAlpha) {
        consumer.vertex(entry, bx1, yBot, bz1).texture(0.0F, 1.0F).color(rLight, gProg, bMat, aAlpha);
        consumer.vertex(entry, tx1, yTop, tz1).texture(0.0F, 0.0F).color(rLight, gProg, bMat, aAlpha);
        consumer.vertex(entry, tx2, yTop, tz2).texture(1.0F, 0.0F).color(rLight, gProg, bMat, aAlpha);
        consumer.vertex(entry, bx2, yBot, bz2).texture(1.0F, 1.0F).color(rLight, gProg, bMat, aAlpha);
    }

    private void emitWeldedBevel(VertexConsumer consumer, MatrixStack.Entry entry,
                                 float tx1, float tz1, float tx2, float tz2,
                                 float ox1, float oz1, float ox2, float oz2,
                                 float ty1, float ty2, float baseCamY, float progress,
                                 float u1, float u2,
                                 int rLight1, int rLight2, int gProg, int aAlpha) {
        float[] horizT = {0.00F, 0.50F, 0.866F, 1.00F};
        float[] dropT  = {0.00F, 0.134F, 0.50F, 1.00F};
        float[] vCoords = {0.00F, 0.18F, 0.48F, 0.82F};
        int matCurve = 232;

        float prevX1 = tx1, prevZ1 = tz1, prevX2 = tx2, prevZ2 = tz2;
        float prevY1 = ty1, prevY2 = ty2, prevV = vCoords[0];

        for (int s = 1; s < 4; s++) {
            float ht = horizT[s];
            float dt = dropT[s];
            float nx1 = MathHelper.lerp(ht, tx1, ox1);
            float nz1 = MathHelper.lerp(ht, tz1, oz1);
            float nx2 = MathHelper.lerp(ht, tx2, ox2);
            float nz2 = MathHelper.lerp(ht, tz2, oz2);
            float ny1 = MathHelper.lerp(dt, ty1, baseCamY);
            float ny2 = MathHelper.lerp(dt, ty2, baseCamY);
            float nv = vCoords[s];

            consumer.vertex(entry, nx1, ny1, nz1).texture(u1, nv).color(rLight1, gProg, matCurve, aAlpha);
            consumer.vertex(entry, prevX1, prevY1, prevZ1).texture(u1, prevV).color(rLight1, gProg, matCurve, aAlpha);
            consumer.vertex(entry, prevX2, prevY2, prevZ2).texture(u2, prevV).color(rLight2, gProg, matCurve, aAlpha);
            consumer.vertex(entry, nx2, ny2, nz2).texture(u2, nv).color(rLight2, gProg, matCurve, aAlpha);

            prevX1 = nx1; prevZ1 = nz1; prevX2 = nx2; prevZ2 = nz2;
            prevY1 = ny1; prevY2 = ny2; prevV = nv;
        }

        float skirtDrop = 0.028F + progress * 0.052F;
        float botY1 = baseCamY - skirtDrop;
        float botY2 = baseCamY - skirtDrop;

        consumer.vertex(entry, ox1, botY1, oz1).texture(u1, 1.0F).color(rLight1, gProg, matCurve, aAlpha);
        consumer.vertex(entry, ox1, baseCamY, oz1).texture(u1, prevV).color(rLight1, gProg, matCurve, aAlpha);
        consumer.vertex(entry, ox2, baseCamY, oz2).texture(u2, prevV).color(rLight2, gProg, matCurve, aAlpha);
        consumer.vertex(entry, ox2, botY2, oz2).texture(u2, 1.0F).color(rLight2, gProg, matCurve, aAlpha);
    }

    private static float smoothNoise(float x, float z) {
        int ix = MathHelper.floor(x);
        int iz = MathHelper.floor(z);
        float fx = x - ix;
        float fz = z - iz;
        float ux = fx * fx * (3.0F - 2.0F * fx);
        float uz = fz * fz * (3.0F - 2.0F * fz);
        float n00 = lattice(ix, iz);
        float n10 = lattice(ix + 1, iz);
        float n01 = lattice(ix, iz + 1);
        float n11 = lattice(ix + 1, iz + 1);
        return MathHelper.lerp(uz, MathHelper.lerp(ux, n00, n10), MathHelper.lerp(ux, n01, n11));
    }

    private static float lattice(int x, int z) {
        int h = x * 668265261 ^ z * 374761393;
        h ^= h >>> 15;
        h *= -2048144789;
        h ^= h >>> 13;
        return (h & 0xFFFFFF) * 5.960465E-8F;
    }

    private static float lattice3(int x, int y, int z) {
        int h = x * 668265261 ^ y * 1597334677 ^ z * 374761393;
        h ^= h >>> 15;
        h *= -2048144789;
        h ^= h >>> 13;
        return (h & 0xFFFFFF) * 5.960465E-8F;
    }
}
