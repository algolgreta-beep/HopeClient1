package dev.wtfpolar.utils.aethereal;

import baritone.api.utils.IPlayerContext;
import baritone.api.utils.RayTraceUtils;
import baritone.api.utils.Rotation;
import baritone.api.utils.RotationUtils;
import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import dev.wtfpolar.utils.annotation.IMinecraft;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.util.shape.VoxelShape;

import java.util.Optional;

public final class AetherealMultipointHelper implements IMinecraft {
    private static final double[] GRID = {0.20D, 0.35D, 0.50D, 0.65D, 0.80D};

    private AetherealMultipointHelper() {
    }

    public static Optional<Rotation> calculateBestBlockRotation(BlockPos pos) {
        if (mc.player == null || mc.world == null || pos == null) {
            return Optional.empty();
        }
        try {
            IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
            if (baritone != null && baritone.getPlayerContext() != null) {
                return calculateBestBlockRotation(baritone.getPlayerContext(), pos, 4.5D, mc.player.isSneaking());
            }
        } catch (Throwable ignored) {
        }
        return Optional.empty();
    }

    public static Optional<Rotation> calculateBestBlockRotation(IPlayerContext ctx, BlockPos pos, double range, boolean sneaking) {
        if (ctx == null || ctx.player() == null || ctx.world() == null || pos == null) {
            return Optional.empty();
        }

        Rotation currentRot = AetherealRotationController.hasActiveRotation()
                ? new Rotation(AetherealRotationController.getCurrentYaw(), AetherealRotationController.getCurrentPitch())
                : (ctx.player() != null ? new Rotation(ctx.player().getYaw(), ctx.player().getPitch()) : ctx.playerRotations());

        HitResult curHit = RayTraceUtils.rayTraceTowards(ctx.player(), currentRot, range, sneaking);
        if (curHit != null && curHit.getType() == HitResult.Type.BLOCK && pos.equals(((BlockHitResult) curHit).getBlockPos())) {
            return Optional.of(currentRot);
        }

        Vec3d eye = sneaking ? RayTraceUtils.inferSneakingEyePosition(ctx.player()) : ctx.player().getEyePos();
        BlockState state = ctx.world().getBlockState(pos);
        VoxelShape shape = state.getOutlineShape(ctx.world(), pos, ShapeContext.of(ctx.player()));

        double minX = shape.isEmpty() ? 0.0D : shape.getMin(Direction.Axis.X);
        double maxX = shape.isEmpty() ? 1.0D : shape.getMax(Direction.Axis.X);
        double minY = shape.isEmpty() ? 0.0D : shape.getMin(Direction.Axis.Y);
        double maxY = shape.isEmpty() ? 1.0D : shape.getMax(Direction.Axis.Y);
        double minZ = shape.isEmpty() ? 0.0D : shape.getMin(Direction.Axis.Z);
        double maxZ = shape.isEmpty() ? 1.0D : shape.getMax(Direction.Axis.Z);

        Vec3d center = new Vec3d(pos.getX() + (minX + maxX) * 0.5D, pos.getY() + (minY + maxY) * 0.5D, pos.getZ() + (minZ + maxZ) * 0.5D);

        Rotation bestRot = null;
        double minScore = Double.MAX_VALUE;

        for (Direction face : Direction.values()) {
            Vec3d normal = Vec3d.of(face.getVector());
            Vec3d toEye = eye.subtract(center);
            if (normal.dotProduct(toEye) <= 0.0D) {
                continue;
            }

            for (double u : GRID) {
                for (double v : GRID) {
                    double ox, oy, oz;
                    switch (face.getAxis()) {
                        case X -> {
                            ox = face.getDirection() == Direction.AxisDirection.POSITIVE ? maxX : minX;
                            oy = minY + (maxY - minY) * u;
                            oz = minZ + (maxZ - minZ) * v;
                        }
                        case Y -> {
                            oy = face.getDirection() == Direction.AxisDirection.POSITIVE ? maxY : minY;
                            ox = minX + (maxX - minX) * u;
                            oz = minZ + (maxZ - minZ) * v;
                        }
                        default -> {
                            oz = face.getDirection() == Direction.AxisDirection.POSITIVE ? maxZ : minZ;
                            ox = minX + (maxX - minX) * u;
                            oy = minY + (maxY - minY) * u;
                        }
                    }

                    Vec3d point = new Vec3d(pos.getX() + ox, pos.getY() + oy, pos.getZ() + oz);
                    if (eye.distanceTo(point) > range) {
                        continue;
                    }

                    Rotation candidate = RotationUtils.calcRotationFromVec3d(eye, point, currentRot);
                    HitResult hit = RayTraceUtils.rayTraceTowards(ctx.player(), candidate, range, sneaking);
                    if (hit != null && hit.getType() == HitResult.Type.BLOCK) {
                        BlockHitResult bhr = (BlockHitResult) hit;
                        if (pos.equals(bhr.getBlockPos())) {
                            float dy = Math.abs(MathHelper.wrapDegrees(candidate.getYaw() - currentRot.getYaw()));
                            float dp = Math.abs(candidate.getPitch() - currentRot.getPitch());
                            double score = Math.hypot(dy, dp);
                            if (score < minScore) {
                                minScore = score;
                                bestRot = candidate;
                            }
                        }
                    }
                }
            }
        }

        return Optional.ofNullable(bestRot);
    }
}
