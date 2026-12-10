package dev.wtfpolar.module.impl.utils.autoend;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.pathing.goals.Goal;
import baritone.api.pathing.goals.GoalBlock;
import baritone.api.pathing.goals.GoalComposite;
import baritone.api.pathing.goals.GoalNear;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;

final class EndNavigator {
    private static final int FAIL_IDLE_TICKS = 20;
    private static final Map<baritone.api.Settings.Setting<?>, Object> SAVED = new HashMap<>();

    private final MinecraftClient mc;
    private BlockPos target;
    private List<BlockPos> anyTargets = List.of();
    private int radius;
    private int idleTicks;
    private boolean failed;
    private boolean requested;

    EndNavigator(MinecraftClient mc) {
        this.mc = mc;
    }

    boolean navigateTo(BlockPos pos, int radius, boolean force) {
        if (pos == null) return false;
        if (!force && requested && pos.equals(target) && isActive()) return true;
        Goal goal = radius <= 0 ? new GoalBlock(pos) : new GoalNear(pos, radius);
        if (!setGoal(goal)) return false;
        this.target = pos.toImmutable();
        this.anyTargets = List.of();
        this.radius = Math.max(0, radius);
        this.idleTicks = 0;
        this.failed = false;
        this.requested = true;
        return true;
    }

    boolean navigateToAny(List<BlockPos> positions, boolean force) {
        if (positions == null || positions.isEmpty()) return false;
        if (!force && requested && positions.equals(anyTargets) && isActive()) return true;
        Goal[] goals = positions.stream().map(GoalBlock::new).toArray(Goal[]::new);
        if (!setGoal(new GoalComposite(goals))) return false;
        this.target = positions.get(0).toImmutable();
        this.anyTargets = List.copyOf(positions);
        this.radius = 0;
        this.idleTicks = 0;
        this.failed = false;
        this.requested = true;
        return true;
    }

    void tick() {
        ClientPlayerEntity player = mc.player;
        if (!requested || target == null || player == null) return;
        if (isActive()) {
            idleTicks = 0;
            return;
        }
        if (reached(player)) {
            requested = false;
            return;
        }
        if (++idleTicks >= FAIL_IDLE_TICKS) failed = true;
    }

    private boolean reached(ClientPlayerEntity player) {
        BlockPos at = player.getBlockPos();
        if (!anyTargets.isEmpty()) return anyTargets.contains(at);
        double limit = (radius + 1.0) * (radius + 1.0);
        return at.getSquaredDistance(target) <= limit;
    }

    boolean isActive() {
        try {
            IBaritone b = baritone();
            return b.getCustomGoalProcess().isActive() || b.getPathingBehavior().isPathing();
        } catch (Throwable ignored) {
            return false;
        }
    }

    boolean hasFailed() {
        return failed;
    }

    BlockPos targetPosition() {
        return requested ? target : null;
    }

    void stop() {
        try {
            baritone().getPathingBehavior().cancelEverything();
        } catch (Throwable ignored) {
        }
        target = null;
        anyTargets = List.of();
        requested = false;
        failed = false;
        idleTicks = 0;
    }

    void moveInWorldDirection(double dx, double dz) {
        ClientPlayerEntity player = mc.player;
        if (player == null) return;
        boolean move = dx * dx + dz * dz > 1.0E-6;
        if (move) player.setYaw(MathHelper.wrapDegrees((float) Math.toDegrees(Math.atan2(dz, dx)) - 90.0F));
        mc.options.forwardKey.setPressed(move);
    }

    boolean isStandable(BlockPos pos) {
        ClientWorld world = mc.world;
        if (world == null || pos == null) return false;
        BlockState feet = world.getBlockState(pos);
        BlockState head = world.getBlockState(pos.up());
        BlockState floor = world.getBlockState(pos.down());
        if (!feet.getCollisionShape(world, pos).isEmpty() || !head.getCollisionShape(world, pos.up()).isEmpty()) return false;
        if (!feet.getFluidState().isEmpty() || floor.isOf(Blocks.LAVA) || floor.isOf(Blocks.MAGMA_BLOCK)) return false;
        return !floor.getCollisionShape(world, pos.down()).isEmpty();
    }

    static boolean available() {
        try {
            return baritone() != null;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static IBaritone baritone() {
        return BaritoneAPI.getProvider().getPrimaryBaritone();
    }

    private boolean setGoal(Goal goal) {
        try {
            baritone().getCustomGoalProcess().setGoalAndPath(goal);
            return true;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static <T> void set(baritone.api.Settings.Setting<T> setting, T value) {
        SAVED.putIfAbsent(setting, setting.value);
        setting.value = value;
    }

    @SuppressWarnings("unchecked")
    static void applySettings(boolean enable) {
        if (!available()) return;
        try {
            if (enable) {
                var s = BaritoneAPI.getSettings();
                set(s.allowBreak, false);
                set(s.allowPlace, false);
                set(s.allowParkour, false);
                set(s.allowWaterBucketFall, false);
                set(s.allowSprint, true);
                set(s.chatControl, false);
                set(s.maxFallHeightNoWater, 3);
            } else {
                for (var entry : SAVED.entrySet()) {
                    ((baritone.api.Settings.Setting<Object>) entry.getKey()).value = entry.getValue();
                }
                SAVED.clear();
            }
        } catch (Throwable ignored) {
        }
    }
}
