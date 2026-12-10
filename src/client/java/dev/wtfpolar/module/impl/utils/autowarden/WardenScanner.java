package dev.wtfpolar.module.impl.utils.autowarden;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.SignBlockEntity;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.decoration.ArmorStandEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

final class WardenScanner {
    private static final long OBSERVATION_TTL = 1_800_000L;
    private static final long FAILED_TTL = 90_000L;
    private static final long DIRECT_SCAN_INTERVAL = 1_000L;

    private final Map<BlockPos, MutableChest> known = new HashMap<>();
    private final Map<BlockPos, Long> failedUntil = new HashMap<>();
    private final Set<BlockPos> looted = new HashSet<>();
    private long lastDirectScan;

    List<ChestObservation> scanLootChests(ClientWorld world, ClientPlayerEntity player, int radius, int crowdRadius, long now) {
        radius = Math.max(8, Math.min(128, radius));
        Box entityBounds = player.getBoundingBox().expand(radius, 32.0, radius);
        for (ArmorStandEntity stand : world.getEntitiesByClass(ArmorStandEntity.class, entityBounds, e -> e.hasCustomName() && e.getCustomName() != null)) {
            WardenParsers.parseChestTimer(stand.getCustomName().getString())
                    .ifPresent(timer -> findContainerNear(world, stand.getBlockPos()).ifPresent(pos -> observeTimer(pos, timer, now)));
        }

        if (now - lastDirectScan >= DIRECT_SCAN_INTERVAL) {
            lastDirectScan = now;
            int direct = Math.min(48, radius);
            BlockPos origin = player.getBlockPos();
            BlockPos.Mutable cursor = new BlockPos.Mutable();
            for (int x = -direct; x <= direct; x++) {
                for (int z = -direct; z <= direct; z++) {
                    int wx = origin.getX() + x;
                    int wz = origin.getZ() + z;
                    if (!world.getChunkManager().isChunkLoaded(wx >> 4, wz >> 4)) continue;
                    for (int y = -10; y <= 10; y++) {
                        cursor.set(wx, origin.getY() + y, wz);
                        if (isContainer(world.getBlockState(cursor))) {
                            BlockPos canonical = canonicalContainer(world, cursor.toImmutable());
                            known.computeIfAbsent(canonical, p -> new MutableChest(p, -1, now, false, false));
                        }
                    }
                }
            }
        }

        known.values().removeIf(v -> now - v.lastSeenAt > OBSERVATION_TTL);
        failedUntil.entrySet().removeIf(e -> e.getValue() <= now);
        List<ChestObservation> result = new ArrayList<>();
        for (MutableChest value : known.values()) {
            if (!looted.contains(value.position) && failedUntil.getOrDefault(value.position, 0L) <= now) {
                result.add(value.snapshot(nearbyPlayers(world, player, value.position, crowdRadius)));
            }
        }
        result.sort(Comparator.comparingLong(v -> v.position().asLong()));
        return result;
    }

    Optional<ChestObservation> selectBest(Collection<ChestObservation> candidates, Vec3d origin, int maxWaitSeconds, double crowdPenalty, long now) {
        ChestObservation selected = null;
        double best = Double.POSITIVE_INFINITY;
        for (ChestObservation candidate : candidates) {
            int remaining = candidate.remainingSeconds(now);
            if (candidate.timerKnown() && remaining > Math.max(0, maxWaitSeconds)) continue;
            double score = remaining * 4.0
                    + Vec3d.ofCenter(candidate.position()).distanceTo(origin)
                    + (candidate.timerKnown() ? 0.0 : 30.0)
                    + candidate.nearbyPlayers() * crowdPenalty;
            if (score < best) {
                selected = candidate;
                best = score;
            }
        }
        return Optional.ofNullable(selected);
    }

    List<StorageChest> scanStorage(ClientWorld world, BlockPos center, int radius) {
        int r = Math.max(4, Math.min(48, radius));
        Map<BlockPos, StorageChest> result = new LinkedHashMap<>();
        for (int x = -r; x <= r; x++) {
            for (int z = -r; z <= r; z++) {
                if (!world.getChunkManager().isChunkLoaded((center.getX() + x) >> 4, (center.getZ() + z) >> 4)) continue;
                for (int y = -8; y <= 8; y++) {
                    BlockPos pos = center.add(x, y, z);
                    if (!isContainer(world.getBlockState(pos))) continue;
                    BlockPos canonical = canonicalContainer(world, pos);
                    if (result.containsKey(canonical)) continue;
                    boolean signed = !signText(world, canonical).isBlank();
                    result.put(canonical, new StorageChest(canonical, signed ? StorageKind.RESTOCK : StorageKind.DEPOSIT));
                }
            }
        }
        return result.values().stream().sorted(Comparator.comparingDouble(v -> v.position().getSquaredDistance(center))).toList();
    }

    void markLooted(BlockPos pos) {
        if (pos != null) looted.add(pos.toImmutable());
    }

    void markFailed(BlockPos pos, long now) {
        if (pos != null) failedUntil.put(pos.toImmutable(), now + FAILED_TTL);
    }

    void clearLootedCycle() {
        looted.clear();
    }

    void clearWorld() {
        known.clear();
        failedUntil.clear();
        looted.clear();
        lastDirectScan = 0L;
    }

    private void observeTimer(BlockPos pos, WardenParsers.TimerReading timer, long now) {
        BlockPos key = pos.toImmutable();
        MutableChest existing = known.get(key);
        if (existing == null) {
            known.put(key, new MutableChest(key, timer.remainingSeconds(), now, true, timer.openNow()));
        } else {
            existing.observedSeconds = timer.remainingSeconds();
            existing.observedAt = now;
            existing.lastSeenAt = now;
            existing.timerKnown = true;
            existing.openNow = timer.openNow();
        }
    }

    private static Optional<BlockPos> findContainerNear(ClientWorld world, BlockPos stand) {
        BlockPos selected = null;
        double best = Double.POSITIVE_INFINITY;
        for (int x = -2; x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                for (int y = -3; y <= 1; y++) {
                    BlockPos pos = stand.add(x, y, z);
                    if (isContainer(world.getBlockState(pos))) {
                        double d = pos.getSquaredDistance(stand);
                        if (d < best) {
                            selected = canonicalContainer(world, pos);
                            best = d;
                        }
                    }
                }
            }
        }
        return Optional.ofNullable(selected);
    }

    private static int nearbyPlayers(ClientWorld world, ClientPlayerEntity self, BlockPos chest, int radius) {
        if (radius <= 0) return 0;
        return world.getEntitiesByClass(PlayerEntity.class, new Box(chest).expand(radius), p -> p != self).size();
    }

    private static boolean isContainer(BlockState state) {
        Block block = state.getBlock();
        return block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block == Blocks.BARREL;
    }

    private static BlockPos canonicalContainer(ClientWorld world, BlockPos pos) {
        Block block = world.getBlockState(pos).getBlock();
        if (block != Blocks.CHEST && block != Blocks.TRAPPED_CHEST) return pos.toImmutable();
        BlockPos selected = pos;
        for (Direction direction : Direction.Type.HORIZONTAL) {
            BlockPos adjacent = pos.offset(direction);
            if (world.getBlockState(adjacent).getBlock() == block && adjacent.asLong() < selected.asLong()) {
                selected = adjacent;
            }
        }
        return selected.toImmutable();
    }

    private static String signText(ClientWorld world, BlockPos container) {
        StringBuilder out = new StringBuilder();
        appendSigns(world, container, out);
        Block block = world.getBlockState(container).getBlock();
        if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST) {
            for (Direction direction : Direction.Type.HORIZONTAL) {
                BlockPos adjacent = container.offset(direction);
                if (world.getBlockState(adjacent).getBlock() == block) appendSigns(world, adjacent, out);
            }
        }
        return WardenParsers.normalize(out.toString());
    }

    private static void appendSigns(ClientWorld world, BlockPos container, StringBuilder out) {
        for (Direction direction : Direction.values()) {
            if (world.getBlockEntity(container.offset(direction)) instanceof SignBlockEntity sign) {
                for (Text line : sign.getFrontText().getMessages(false)) out.append(' ').append(line.getString());
                for (Text line : sign.getBackText().getMessages(false)) out.append(' ').append(line.getString());
            }
        }
    }

    record ChestObservation(BlockPos position, int observedSeconds, long observedAt, boolean timerKnown, boolean openNow, int nearbyPlayers) {
        int remainingSeconds(long now) {
            if (!timerKnown || openNow) return 0;
            long elapsed = Math.max(0L, now - observedAt) / 1000L;
            return (int) Math.max(0L, observedSeconds - elapsed);
        }
    }

    record StorageChest(BlockPos position, StorageKind kind) {
    }

    enum StorageKind {
        DEPOSIT,
        RESTOCK
    }

    private static final class MutableChest {
        private final BlockPos position;
        private int observedSeconds;
        private long observedAt;
        private long lastSeenAt;
        private boolean timerKnown;
        private boolean openNow;

        private MutableChest(BlockPos position, int observedSeconds, long observedAt, boolean timerKnown, boolean openNow) {
            this.position = position;
            this.observedSeconds = observedSeconds;
            this.observedAt = observedAt;
            this.lastSeenAt = observedAt;
            this.timerKnown = timerKnown;
            this.openNow = openNow;
        }

        private ChestObservation snapshot(int nearbyPlayers) {
            return new ChestObservation(position, observedSeconds, observedAt, timerKnown, openNow, nearbyPlayers);
        }
    }
}
