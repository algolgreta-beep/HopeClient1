package dev.wtfpolar.module.impl.player;

import net.minecraft.block.FallingBlock;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.network.packet.c2s.play.PlayerMoveC2SPacket;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Box;
import net.minecraft.world.RaycastContext;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.event_impl.EventMoveInput;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.manager.rotation.FreeLookUtil;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;

@ModuleInfo(name = "Scaffold", desc = "Автоматическое строительство мостов под игроком", category = Category.PLAYER)
public final class Scaffold extends Module {
    private final ModeSetting mode = new ModeSetting(this, "Режим", "Normal", "GodBridge", "Moonwalk", "Telly", "Andromeda");
    private final ModeSetting timing = new ModeSetting(this, "Скорость", "CPS", "Dynamic");
    private final SliderSetting cps = new SliderSetting(this, "CPS", 12, 1, 20, 1);
    private final BooleanSetting autoSlot = new BooleanSetting(this, "Автовыбор блоков", true);
    private final BooleanSetting keepLevel = new BooleanSetting(this, "Сохранять высоту моста", true);
    private final BooleanSetting autoJump = new BooleanSetting(this, "Прыжки режима", true);
    private final BooleanSetting swing = new BooleanSetting(this, "Взмах руки", true);

    private long nextAttempt;
    private final SliderSetting turnSpeed = new SliderSetting(this, "Скорость ротации", 90, 15, 180, 5);
    private static final int ROTATION_PRIORITY = 45;
    private boolean aiming;
    private Rotation requestedRotation;
    private int bridgeY = Integer.MIN_VALUE;
    private int placedSinceJump;
    private BlockPos lastPlaced;
    private BlockPos roofSeed;
    private BlockPos pendingRoof;
    private net.minecraft.client.world.ClientWorld activeWorld;

    @Override
    public void onEnable() {
        reset();
    }

    @Override
    public void onDisable() {
        reset();
    }

    private void reset() {
        releaseRotation();
        nextAttempt = 0;
        bridgeY = Integer.MIN_VALUE;
        placedSinceJump = 0;
        lastPlaced = null;
        roofSeed = null;
        pendingRoof = null;
        activeWorld = null;
    }

    private void releaseRotation() {
        if (aiming && RotationProcess.currentPriority == ROTATION_PRIORITY
                && RotationProcess.targetRotation == requestedRotation) {
            RotationProcess.currentTask = RotationProcess.RotationTask.RESET;
        }
        aiming = false;
        requestedRotation = null;
    }

    @EventHandler
    public void onMoveInput(EventMoveInput event) {
        if (aiming && mc.player != null && RotationProcess.targetRotation == requestedRotation
                && RotationProcess.currentTask == RotationProcess.RotationTask.AIM) {
            correctMovement(event);
        }
    }

    private void correctMovement(EventMoveInput event) {
        float forward = event.getForward();
        float strafe = event.getStrafe();
        if (forward == 0 && strafe == 0) return;
        double desired = movementAngle(FreeLookUtil.freeYaw, forward, strafe);
        double best = Double.MAX_VALUE;
        float bestForward = 0, bestStrafe = 0;
        for (int f = -1; f <= 1; f++) {
            for (int s = -1; s <= 1; s++) {
                if (f == 0 && s == 0) continue;
                double error = Math.abs(MathHelper.wrapDegrees(
                        movementAngle(mc.player.getYaw(), f, s) - desired));
                if (error < best) {
                    best = error;
                    bestForward = f;
                    bestStrafe = s;
                }
            }
        }
        event.setForward(bestForward);
        event.setStrafe(bestStrafe);
    }

    private double movementAngle(float yaw, float forward, float strafe) {
        return yaw + Math.toDegrees(Math.atan2(-strafe, forward));
    }

    private BlockHitResult aimAt(BlockHitResult target) {
        if (RotationProcess.currentPriority > ROTATION_PRIORITY) {
            releaseRotation();
            return null;
        }
        Vec3d delta = target.getPos().subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(delta.z, delta.x)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z)));
        requestedRotation = new Rotation(yaw, pitch);
        RotationProcess.update(requestedRotation, turnSpeed.getValue(), turnSpeed.getValue(),
                45, 45, 1, ROTATION_PRIORITY, false);
        aiming = true;
        Vec3d eye = mc.player.getEyePos();
        BlockHitResult ray = mc.world.raycast(new RaycastContext(eye,
                eye.add(mc.player.getRotationVec(1).multiply(mc.player.getBlockInteractionRange())),
                RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
        if (ray.getType() != HitResult.Type.BLOCK || !ray.getBlockPos().equals(target.getBlockPos())
                || ray.getSide() != target.getSide()) return null;
        return ray;
    }

    @EventHandler
    public void onTick(EventTick event) {
        if (mc.player == null || mc.world == null || mc.interactionManager == null) {
            reset();
            return;
        }
        if (activeWorld != mc.world) {
            reset();
            activeWorld = mc.world;
        }
        if (mc.currentScreen != null || mc.player.isSpectator() || !mc.player.isAlive()
                || mc.player.isUsingItem() || mc.player.isGliding() || mc.player.hasVehicle()
                || mc.player.isTouchingWater() || mc.player.isInLava()
                || mc.player.getAbilities().flying) {
            releaseRotation();
            return;
        }

        int feetY = (int) Math.floor(mc.player.getY() - 0.01);
        if (bridgeY == Integer.MIN_VALUE || !keepLevel.getValue() || feetY < bridgeY
                || (mc.player.isOnGround() && feetY != bridgeY)) bridgeY = feetY;

        Vec3d velocity = mc.player.getVelocity();
        double speed = Math.sqrt(velocity.x * velocity.x + velocity.z * velocity.z);
        long now = System.nanoTime();

        int slot = findSlot();
        if (slot < 0) {
            releaseRotation();
            return;
        }
        maybeJump(speed);
        BlockPos under = BlockPos.ofFloored(mc.player.getX(), bridgeY, mc.player.getZ());
        BlockHitResult hit = findPlacement(under);
        if (!mode.is("Andromeda")) {
            roofSeed = null;
            pendingRoof = null;
        } else if (hit == null) {
            hit = findAndromedaRoof(under, velocity);
        }
        if (hit == null && speed > 0.01) {
            double lead = mode.is("Andromeda") ? 2.5 : mode.is("Telly") ? 2.0
                    : mode.is("Moonwalk") ? 1.5 : mode.is("GodBridge") ? 1.25 : 1.0;
            double dx = velocity.x * lead;
            double dz = velocity.z * lead;
            double length = Math.sqrt(dx * dx + dz * dz);
            if (length > 0.85) { dx *= 0.85 / length; dz *= 0.85 / length; }
            BlockPos ahead = BlockPos.ofFloored(mc.player.getX() + dx, bridgeY, mc.player.getZ() + dz);
            if (!ahead.equals(under)) hit = findPlacement(ahead);
        }
        if (hit == null) {
            releaseRotation();
            return;
        }
        hit = aimAt(hit);
        if (hit == null || now < nextAttempt) return;

        double rate = cps.getValue();
        if (timing.is("Dynamic")) {
            double surfaces = mode.is("Andromeda") ? 2.0 : 1.0;
            rate = Math.min(rate, Math.max(4.0, speed * 20.0 * 1.8 * surfaces));
        }
        long interval = (long) (1_000_000_000.0 / Math.max(1.0, rate));
        nextAttempt = Math.max(nextAttempt, now - 50_000_000L) + interval;
        int previous = mc.player.getInventory().getSelectedSlot();
        try {
            mc.player.getInventory().setSelectedSlot(slot);
            mc.player.networkHandler.sendPacket(new PlayerMoveC2SPacket.LookAndOnGround(
                    mc.player.getYaw(), mc.player.getPitch(), mc.player.isOnGround(), mc.player.horizontalCollision));
            if (mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit).isAccepted()) {
                BlockPos placed = hit.getBlockPos().offset(hit.getSide());
                if (!placed.equals(lastPlaced)) {
                    placedSinceJump++;
                    lastPlaced = placed;
                }
                if (swing.getValue()) mc.player.swingHand(Hand.MAIN_HAND);
            }
        } finally {
            mc.player.getInventory().setSelectedSlot(previous);
        }
    }

    private void maybeJump(double speed) {
        boolean moving = mc.options.forwardKey.isPressed() || mc.options.backKey.isPressed()
                || mc.options.leftKey.isPressed() || mc.options.rightKey.isPressed();
        if (!autoJump.getValue() || !moving || speed < 0.04 || !mc.player.isOnGround()
                || mc.player.isSneaking() || mc.options.jumpKey.isPressed()) return;
        boolean periodic = mode.is("GodBridge") && placedSinceJump >= 8;
        boolean running = mode.is("Telly") || mode.is("Andromeda");
        if (periodic || running) {
            float placementYaw = mc.player.getYaw();
            float travelYaw = aiming && RotationProcess.targetRotation == requestedRotation
                    ? FreeLookUtil.freeYaw : placementYaw;
            Vec3d velocity = mc.player.getVelocity();
            if (speed > 0.04) travelYaw = (float) Math.toDegrees(Math.atan2(-velocity.x, velocity.z));
            try {
                mc.player.setYaw(travelYaw);
                mc.player.jump();
            } finally {
                mc.player.setYaw(placementYaw);
            }
            placedSinceJump = 0;
        }
    }

    private int findSlot() {
        int current = mc.player.getInventory().getSelectedSlot();
        if (usable(mc.player.getInventory().getStack(current))) return current;
        if (!autoSlot.getValue()) return -1;
        int best = -1;
        int count = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.getCount() > count && usable(stack)) {
                count = stack.getCount();
                best = i;
            }
        }
        return best;
    }

    private BlockHitResult findAndromedaRoof(BlockPos under, Vec3d velocity) {
        if (pendingRoof != null) {
            if (pendingRoof.getY() != bridgeY + 3
                    || mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(pendingRoof)) > 16
                    || !mc.world.getBlockState(pendingRoof).isReplaceable()) {
                pendingRoof = null;
            } else {
                BlockHitResult pending = findPlacement(pendingRoof);
                if (pending != null) return pending;
            }
        }
        BlockPos overhead = under.up(3);
        BlockPos ahead = BlockPos.ofFloored(mc.player.getX() + velocity.x * 2,
                bridgeY + 3, mc.player.getZ() + velocity.z * 2);
        for (BlockPos target : new BlockPos[]{overhead, ahead}) {
            BlockHitResult hit = connectRoof(target);
            if (hit != null) {
                pendingRoof = hit.getBlockPos().offset(hit.getSide());
                return hit;
            }
        }
        if (!mc.world.getBlockState(overhead).isReplaceable()) return null;
        if (roofSeed == null || roofSeed.getY() != bridgeY
                || mc.player.getEyePos().squaredDistanceTo(Vec3d.ofCenter(roofSeed.up(2))) > 16) {
            Direction side = Math.abs(velocity.x) > Math.abs(velocity.z) ? Direction.SOUTH : Direction.EAST;
            roofSeed = under.offset(side);
            if (new Box(roofSeed.up()).intersects(mc.player.getBoundingBox())) {
                roofSeed = under.offset(side.getOpposite());
            }
        }
        for (int height = 0; height <= 3; height++) {
            BlockPos target = roofSeed.up(height);
            if (!mc.world.getBlockState(target).isReplaceable()) continue;
            return findPlacement(target);
        }
        return null;
    }

    private BlockHitResult connectRoof(BlockPos destination) {
        BlockHitResult direct = findPlacement(destination);
        if (direct != null) return direct;
        if (!mc.world.getBlockState(destination).isReplaceable()) return null;
        java.util.ArrayDeque<BlockPos> queue = new java.util.ArrayDeque<>();
        java.util.Map<BlockPos, Integer> depth = new java.util.HashMap<>();
        queue.add(destination);
        depth.put(destination, 0);
        Direction[] horizontal = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
        while (!queue.isEmpty()) {
            BlockPos cell = queue.removeFirst();
            int distance = depth.get(cell);
            if (distance >= 4) continue;
            for (Direction direction : horizontal) {
                BlockPos neighbor = cell.offset(direction);
                if (depth.containsKey(neighbor)) continue;
                depth.put(neighbor, distance + 1);
                var state = mc.world.getBlockState(neighbor);
                if (state.isFullCube(mc.world, neighbor) && !state.hasBlockEntity()) {
                    BlockHitResult step = findPlacement(cell);
                    if (step != null) return step;
                } else if (state.isReplaceable()) {
                    queue.addLast(neighbor);
                }
            }
        }
        return null;
    }

    private boolean usable(ItemStack stack) {
        if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem item)
                || item.getBlock() instanceof FallingBlock) return false;
        var state = item.getBlock().getDefaultState();
        return state.isFullCube(mc.world, BlockPos.ORIGIN) && !state.hasBlockEntity();
    }

    private BlockHitResult findPlacement(BlockPos target) {
        if (!mc.world.isInBuildLimit(target) || !mc.world.getBlockState(target).isReplaceable()) return null;
        if (new Box(target).intersects(mc.player.getBoundingBox())) return null;
        Vec3d eye = mc.player.getEyePos();
        double range = mc.player.getBlockInteractionRange();
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Direction direction : Direction.values()) {
            BlockPos support = target.offset(direction);
            var state = mc.world.getBlockState(support);
            if (!state.isFullCube(mc.world, support) || state.hasBlockEntity()) continue;
            Direction face = direction.getOpposite();
            for (double height : new double[]{0.5, 0.9, 0.1}) {
                Vec3d point = Vec3d.ofCenter(support).add(face.getOffsetX() * 0.5,
                        face.getOffsetY() * 0.5, face.getOffsetZ() * 0.5);
                if (face.getAxis().isHorizontal()) point = new Vec3d(point.x, support.getY() + height, point.z);
                double distance = eye.squaredDistanceTo(point);
                if (distance > range * range || distance >= bestDistance) continue;
                Vec3d end = point.add(Vec3d.ofCenter(support).subtract(point).normalize().multiply(0.001));
                BlockHitResult ray = mc.world.raycast(new RaycastContext(eye, end,
                        RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.NONE, mc.player));
                if (ray.getType() != HitResult.Type.BLOCK || !ray.getBlockPos().equals(support)
                        || ray.getSide() != face) continue;
                best = ray;
                bestDistance = distance;
            }
        }
        return best;
    }
}
