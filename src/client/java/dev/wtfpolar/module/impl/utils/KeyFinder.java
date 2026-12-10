package dev.wtfpolar.module.impl.utils;

import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.block.entity.LootableContainerBlockEntity;
import net.minecraft.block.entity.MobSpawnerBlockEntity;
import net.minecraft.entity.vehicle.ChestMinecartEntity;
import net.minecraft.item.Items;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.chunk.WorldChunk;
import dev.wtfpolar.manager.event_impl.EventRender3D;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.math.ChatUtils;
import dev.wtfpolar.utils.render.RenderUtils3D;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@ModuleInfo(name = "KeyFinder", desc = "Ищет спавнеры и вагонетки с бирками (легкая версия)", category = Category.PVE)
public class KeyFinder extends Module {

    public final SliderSetting radius = new SliderSetting(this, "Радиус", 48.0f, 16.0f, 96.0f, 1.0f);
    public final SliderSetting scanDelay = new SliderSetting(this, "Задержка", 20.0f, 5.0f, 100.0f, 1.0f);
    public final SliderSetting maxTargets = new SliderSetting(this, "Макс. целей", 8.0f, 1.0f, 20.0f, 1.0f);
    public final BooleanSetting showLooted = new BooleanSetting(this, "Залутанные", false);
    public final BooleanSetting boxes = new BooleanSetting(this, "Боксы", true);
    public final BooleanSetting chatNotify = new BooleanSetting(this, "Уведомления", true);

    private static final int COLOR_NOT_LOOTED = ColorUtil.getColor(255, 220, 50, 200);
    private static final int COLOR_LOOTED = ColorUtil.getColor(150, 150, 150, 140);
    private static final int COLOR_HAS_KEY = ColorUtil.getColor(60, 255, 60, 220);

    private final List<KeyTarget> targets = new ArrayList<>();
    private final Set<BlockPos> visited = ConcurrentHashMap.newKeySet();
    private final Set<BlockPos> notified = ConcurrentHashMap.newKeySet();

    private int tick;

    @Override
    protected void onDisable() {
        targets.clear();
        visited.clear();
        notified.clear();
        tick = 0;
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent event) {
        targets.clear();
        visited.clear();
        notified.clear();
        tick = 0;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.world == null || mc.player == null) {
            targets.clear();
            return;
        }
        int delay = Math.max(1, Math.round(scanDelay.getValue()));
        if (++tick % delay != 0) {
            return;
        }
        scan();
    }

    private void scan() {
        float r = radius.getValue();
        double rSq = (double) r * r;
        Vec3d playerPos = mc.player.getEntityPos();
        List<KeyTarget> found = new ArrayList<>();

        int chunkRadius = Math.min(6, (int) Math.ceil(r / 16.0f) + 1);
        int pcx = mc.player.getBlockX() >> 4;
        int pcz = mc.player.getBlockZ() >> 4;

        for (int cx = pcx - chunkRadius; cx <= pcx + chunkRadius; cx++) {
            for (int cz = pcz - chunkRadius; cz <= pcz + chunkRadius; cz++) {
                if (!mc.world.getChunkManager().isChunkLoaded(cx, cz)) {
                    continue;
                }
                WorldChunk chunk;
                try {
                    chunk = mc.world.getChunk(cx, cz);
                } catch (Throwable ignored) {
                    continue;
                }
                if (chunk == null) {
                    continue;
                }
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (!(be instanceof MobSpawnerBlockEntity)) {
                        continue;
                    }
                    BlockPos spawnerPos = be.getPos();
                    if (spawnerPos.getSquaredDistance(playerPos) > rSq) {
                        continue;
                    }
                    KeyTarget target = inspectSpawner(spawnerPos, playerPos);
                    if (target != null) {
                        found.add(target);
                    }
                    if (found.size() >= 40) {
                        break;
                    }
                }
            }
        }

        try {
            Box box = mc.player.getBoundingBox().expand(r);
            for (ChestMinecartEntity minecart : mc.world.getEntitiesByClass(ChestMinecartEntity.class, box, e -> true)) {
                Vec3d pos = minecart.getEntityPos();
                if (playerPos.squaredDistanceTo(pos) > rSq) {
                    continue;
                }
                found.add(inspectMinecart(minecart, playerPos));
                if (found.size() >= 40) {
                    break;
                }
            }
        } catch (Throwable ignored) {
        }

        for (KeyTarget target : found) {
            if (playerPos.squaredDistanceTo(target.renderPos) < 9.0) {
                visited.add(target.blockPos.toImmutable());
            }
        }

        List<KeyTarget> resolved = new ArrayList<>(found.size());
        for (KeyTarget target : found) {
            LootState state = target.state;
            if (visited.contains(target.blockPos)) {
                state = LootState.LOOTED;
            }
            if (state == LootState.LOOTED && !showLooted.getValue()) {
                continue;
            }
            resolved.add(new KeyTarget(target.type, target.renderPos, target.blockPos, state, target.chestCount, target.distance));
        }
        resolved.sort(Comparator.comparingDouble(t -> t.distance));

        int limit = Math.max(1, Math.round(maxTargets.getValue()));
        if (resolved.size() > limit) {
            resolved = resolved.subList(0, limit);
        }

        targets.clear();
        targets.addAll(resolved);

        if (chatNotify.getValue()) {
            for (KeyTarget target : targets) {
                if (target.state == LootState.LOOTED) {
                    continue;
                }
                if (!notified.add(target.blockPos.toImmutable())) {
                    continue;
                }
                String what = target.type == TargetType.SPAWNER
                        ? "Спавнер (" + target.chestCount + " сун.)"
                        : "Вагонетка";
                String extra = target.state == LootState.HAS_KEY_ITEM ? " - ЕСТЬ БИРКА" : "";
                ChatUtils.addChatMessage("[KeyFinder] " + what + extra
                        + " [" + target.blockPos.getX() + ", " + target.blockPos.getY() + ", " + target.blockPos.getZ() + "]"
                        + " (" + Math.round(target.distance) + " бл.)");
            }

            notified.removeIf(pos -> targets.stream().noneMatch(t -> t.blockPos.equals(pos)));
        }
    }

    private KeyTarget inspectSpawner(BlockPos spawnerPos, Vec3d playerPos) {
        List<BlockPos> chests = findNearbyChests(spawnerPos);
        if (chests.isEmpty()) {
            return null;
        }
        boolean sealed = false;
        for (BlockPos chest : chests) {
            if (isSealed(chest)) {
                sealed = true;
                break;
            }
        }
        boolean hasKey = containsKeyItem(chests);
        LootState state = sealed ? LootState.LOOTED : (hasKey ? LootState.HAS_KEY_ITEM : LootState.NOT_LOOTED);
        Vec3d render = new Vec3d(spawnerPos.getX() + 0.5, spawnerPos.getY() + 0.5, spawnerPos.getZ() + 0.5);
        return new KeyTarget(TargetType.SPAWNER, render, spawnerPos, state, chests.size(), Math.sqrt(playerPos.squaredDistanceTo(render)));
    }

    private KeyTarget inspectMinecart(ChestMinecartEntity minecart, Vec3d playerPos) {
        BlockPos pos = minecart.getBlockPos();
        boolean empty;
        try {
            empty = isInventoryEmpty(minecart);
        } catch (Throwable ignored) {
            empty = false;
        }
        boolean hasKey = false;
        if (!empty) {
            try {
                hasKey = containsKeyItem(minecart);
            } catch (Throwable ignored) {
            }
        }
        LootState state = empty ? LootState.LOOTED : (hasKey ? LootState.HAS_KEY_ITEM : LootState.NOT_LOOTED);
        Vec3d render = minecart.getEntityPos();
        return new KeyTarget(TargetType.MINECART, render, pos, state, 0, Math.sqrt(playerPos.squaredDistanceTo(render)));
    }

    private List<BlockPos> findNearbyChests(BlockPos spawnerPos) {
        List<BlockPos> out = new ArrayList<>(4);
        for (int x = -2; x <= 2; x++) {
            for (int y = -4; y <= 4; y++) {
                for (int z = -2; z <= 2; z++) {
                    BlockPos pos = spawnerPos.add(x, y, z);
                    BlockEntity be = mc.world.getBlockEntity(pos);
                    if (be instanceof LootableContainerBlockEntity) {
                        out.add(pos.toImmutable());
                        if (out.size() >= 6) {
                            return out;
                        }
                    }
                }
            }
        }
        return out;
    }

    private boolean isSealed(BlockPos pos) {
        int blocked = 0;
        BlockPos[] neighbours = new BlockPos[]{pos.up(), pos.down(), pos.north(), pos.south(), pos.east(), pos.west()};
        for (BlockPos neighbour : neighbours) {
            BlockState state = mc.world.getBlockState(neighbour);
            if (state.isOpaque()
                    || state.isOf(Blocks.TORCH)
                    || state.isOf(Blocks.RAIL)
                    || state.isOf(Blocks.POWERED_RAIL)
                    || state.isOf(Blocks.DETECTOR_RAIL)
                    || state.isOf(Blocks.ACTIVATOR_RAIL)
                    || state.isOf(Blocks.LAPIS_ORE)) {
                if (++blocked >= 4) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean containsKeyItem(ChestMinecartEntity minecart) {
        for (int i = 0; i < minecart.size(); i++) {
            if (!minecart.getStack(i).isEmpty() && minecart.getStack(i).isOf(Items.NAME_TAG)) {
                return true;
            }
        }
        return false;
    }

    private boolean containsKeyItem(List<BlockPos> chests) {
        for (BlockPos pos : chests) {
            BlockEntity be = mc.world.getBlockEntity(pos);
            if (!(be instanceof LootableContainerBlockEntity chest)) {
                continue;
            }
            try {
                for (int i = 0; i < chest.size(); i++) {
                    if (!chest.getStack(i).isEmpty() && chest.getStack(i).isOf(Items.NAME_TAG)) {
                        return true;
                    }
                }
            } catch (Throwable ignored) {

            }
        }
        return false;
    }

    private boolean isInventoryEmpty(ChestMinecartEntity minecart) {
        for (int i = 0; i < minecart.size(); i++) {
            if (!minecart.getStack(i).isEmpty()) {
                return false;
            }
        }
        return true;
    }

    @EventHandler
    public void onRender3D(EventRender3D event) {
        if (!boxes.getValue() || mc.world == null || mc.player == null || targets.isEmpty()) {
            return;
        }
        for (KeyTarget target : targets) {
            int color = switch (target.state) {
                case NOT_LOOTED -> COLOR_NOT_LOOTED;
                case LOOTED -> COLOR_LOOTED;
                case HAS_KEY_ITEM -> COLOR_HAS_KEY;
            };
            if (target.type == TargetType.SPAWNER) {
                drawBox(target.renderPos.subtract(new Vec3d(0.5, 0.5, 0.5)), 1.0, color);
            } else {
                drawBox(target.renderPos.subtract(new Vec3d(0.5, 0.0, 0.5)), 1.0, color);
            }
        }
    }

    private static void drawBox(Vec3d min, double size, int color) {
        Vec3d[] p = new Vec3d[]{
                min,
                min.add(size, 0, 0),
                min.add(size, 0, size),
                min.add(0, 0, size),
                min.add(0, size, 0),
                min.add(size, size, 0),
                min.add(size, size, size),
                min.add(0, size, size)
        };
        int[][] edges = {{0, 1}, {1, 2}, {2, 3}, {3, 0}, {4, 5}, {5, 6}, {6, 7}, {7, 4}, {0, 4}, {1, 5}, {2, 6}, {3, 7}};
        for (int[] e : edges) {
            RenderUtils3D.drawLineNoDepth(p[e[0]], p[e[1]], color, 2.0f);
        }
    }

    private enum LootState {
        NOT_LOOTED,
        LOOTED,
        HAS_KEY_ITEM
    }

    private enum TargetType {
        MINECART,
        SPAWNER
    }

    private static final class KeyTarget {
        final TargetType type;
        final Vec3d renderPos;
        final BlockPos blockPos;
        final LootState state;
        final int chestCount;
        final double distance;

        KeyTarget(TargetType type, Vec3d renderPos, BlockPos blockPos, LootState state, int chestCount, double distance) {
            this.type = type;
            this.renderPos = renderPos;
            this.blockPos = blockPos;
            this.state = state;
            this.chestCount = chestCount;
            this.distance = distance;
        }
    }
}
