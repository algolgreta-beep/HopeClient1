package dev.wtfpolar.utils.aura;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.Item;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import dev.wtfpolar.Client;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;

import java.util.Comparator;
import java.util.List;

public final class AuraActionUtil {
    private static final MinecraftClient mc = MinecraftClient.getInstance();

    private AuraActionUtil() {
    }

    public static List<PlayerEntity> targets(double range) {
        return mc.world.getPlayers().stream()
                .filter(player -> player != mc.player && player.isAlive() && !player.isSpectator())
                .filter(player -> !Client.get().friendManager().isFriend(player.getName().getString()))
                .filter(player -> mc.player.squaredDistanceTo(player) <= range * range)
                .map(PlayerEntity.class::cast)
                .sorted(Comparator.comparingDouble(mc.player::squaredDistanceTo))
                .toList();
    }

    public static Box predictedBox(PlayerEntity player, int ticks) {
        return player.getBoundingBox().offset(player.getVelocity().multiply(Math.max(0, ticks)));
    }

    public static int findHotbar(Item item) {
        for (int slot = 0; slot < 9; slot++) {
            if (mc.player.getInventory().getStack(slot).isOf(item)) return slot;
        }
        return -1;
    }

    public static int findHotbarWithout(Item item) {
        int selected = mc.player.getInventory().getSelectedSlot();
        if (!mc.player.getInventory().getStack(selected).isOf(item)) return selected;
        for (int slot = 0; slot < 9; slot++) {
            if (!mc.player.getInventory().getStack(slot).isOf(item)) return slot;
        }
        return -1;
    }

    public static boolean interact(BlockHitResult hit, int slot) {
        if (slot < 0) return false;
        int previous = mc.player.getInventory().getSelectedSlot();
        try {
            mc.player.getInventory().setSelectedSlot(slot);
            mc.interactionManager.syncSelectedSlot();
            ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
            if (result.isAccepted()) {
                mc.player.swingHand(Hand.MAIN_HAND);
                return true;
            }
            return false;
        } finally {
            mc.player.getInventory().setSelectedSlot(previous);
            mc.interactionManager.syncSelectedSlot();
        }
    }

    private static final float AIM_YAW = 45.0F;
    private static final float AIM_PITCH = 25.0F;
    private static final float AIM_TOLERANCE = 2.5F;
    private static final int AIM_PRIORITY = 20;
    private static final double ATTACK_REACH_SQ = 9.0D;

    public static Rotation rotationTo(Vec3d point) {
        Vec3d eye = mc.player.getEyePos();
        double dx = point.x - eye.x;
        double dy = point.y - eye.y;
        double dz = point.z - eye.z;
        float yaw = (float) (Math.toDegrees(Math.atan2(dz, dx)) - 90.0);
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        return new Rotation(MathHelper.wrapDegrees(yaw), MathHelper.clamp(pitch, -90.0F, 90.0F));
    }

    public static void aim(Vec3d point) {
        RotationProcess.update(rotationTo(point), AIM_YAW, AIM_PITCH,
                AIM_YAW, AIM_PITCH, 2, AIM_PRIORITY, false);
    }

    public static boolean isAimed(Vec3d point) {
        Rotation target = rotationTo(point);
        Rotation current = new Rotation(mc.player);
        return Math.abs(MathHelper.wrapDegrees(target.getYaw() - current.getYaw())) <= AIM_TOLERANCE
                && Math.abs(target.getPitch() - current.getPitch()) <= AIM_TOLERANCE;
    }

    public static boolean withinAttackReach(Box box) {
        return squaredDistance(box, mc.player.getEyePos()) <= ATTACK_REACH_SQ;
    }

    public static BlockHitResult placementHit(BlockPos pos, boolean throughWalls) {
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();
        for (Direction direction : Direction.values()) {
            BlockPos neighbor = pos.offset(direction);
            var state = mc.world.getBlockState(neighbor);
            if (state.isAir() || state.isReplaceable()) continue;
            Direction side = direction.getOpposite();
            Vec3d point = Vec3d.ofCenter(neighbor).add(Vec3d.of(side.getVector()).multiply(0.5));
            double distance = eye.squaredDistanceTo(point);
            if (distance >= bestDistance || !throughWalls && !visible(point, Double.MAX_VALUE)) continue;
            best = new BlockHitResult(point, side, neighbor, false);
            bestDistance = distance;
        }
        return best;
    }

    public static BlockHitResult topHit(BlockPos base, boolean throughWalls) {
        Vec3d point = new Vec3d(base.getX() + 0.5, base.getY() + 1.0, base.getZ() + 0.5);
        if (!throughWalls && !visible(point, Double.MAX_VALUE)) return null;
        return new BlockHitResult(point, Direction.UP, base, false);
    }

    public static BlockHitResult blockHit(BlockPos pos, boolean throughWalls) {
        BlockHitResult best = null;
        double bestDistance = Double.MAX_VALUE;
        Vec3d eye = mc.player.getEyePos();
        for (Direction side : Direction.values()) {
            Vec3d point = Vec3d.ofCenter(pos).add(Vec3d.of(side.getVector()).multiply(0.5));
            double distance = eye.squaredDistanceTo(point);
            if (distance >= bestDistance || !throughWalls && !visible(point, Double.MAX_VALUE)) continue;
            best = new BlockHitResult(point, side, pos, false);
            bestDistance = distance;
        }
        return best;
    }

    public static boolean visible(Vec3d point, double range) {
        Vec3d eye = mc.player.getEyePos();
        if (eye.squaredDistanceTo(point) > range * range) return false;
        BlockHitResult hit = mc.world.raycast(new RaycastContext(eye, point,
                RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
        return hit.getType() == HitResult.Type.MISS || hit.getPos().squaredDistanceTo(point) < 0.01;
    }

    public static double squaredDistance(Box box, Vec3d point) {
        double x = MathHelper.clamp(point.x, box.minX, box.maxX);
        double y = MathHelper.clamp(point.y, box.minY, box.maxY);
        double z = MathHelper.clamp(point.z, box.minZ, box.maxZ);
        return point.squaredDistanceTo(x, y, z);
    }

    public static boolean noEntities(Box box) {
        return mc.world.getOtherEntities(null, box, entity -> entity.isAlive() && !entity.isSpectator()).isEmpty();
    }

    public static boolean noEntitiesExcept(Box box, Entity ignored) {
        return mc.world.getOtherEntities(null, box,
                entity -> entity != ignored && entity.isAlive() && !entity.isSpectator()).isEmpty();
    }
}
