package dev.wtfpolar.utils.aethereal;

import baritone.api.BaritoneAPI;
import baritone.api.IBaritone;
import baritone.api.pathing.path.IPathExecutor;
import baritone.api.utils.BetterBlockPos;
import baritone.api.utils.Rotation;
import dev.wtfpolar.module.impl.utils.AetherealHelper;
import dev.wtfpolar.utils.aethereal.GCDFixer;
import dev.wtfpolar.utils.annotation.IMinecraft;
import net.minecraft.util.math.MathHelper;

import java.util.List;

public final class AetherealRotationController implements IMinecraft {
    private static float currentYaw = Float.NaN;
    private static float currentPitch = Float.NaN;
    private static float yawVelocity = 0.0F;
    private static float pitchVelocity = 0.0F;
    private static float blockYawVelocity = 0.0F;
    private static float blockPitchVelocity = 0.0F;
    private static float tremorPhase = 0.0F;

    private AetherealRotationController() {
    }

    public static void reset() {
        currentYaw = Float.NaN;
        currentPitch = Float.NaN;
        yawVelocity = 0.0F;
        pitchVelocity = 0.0F;
        blockYawVelocity = 0.0F;
        blockPitchVelocity = 0.0F;
        tremorPhase = 0.0F;
        planTargetYaw = Float.NaN;
        planTick = 0;
        planLen = 0;
    }

    public static boolean hasActiveRotation() {
        return !Float.isNaN(currentYaw) && !Float.isNaN(currentPitch);
    }

    public static float getCurrentYaw() {
        return currentYaw;
    }

    public static float getCurrentPitch() {
        return currentPitch;
    }

    public static Rotation processTarget(Rotation target, boolean block) {
        if (mc.player == null || mc.world == null || target == null) {
            return target;
        }

        if (Float.isNaN(currentYaw) || Float.isNaN(currentPitch)) {
            currentYaw = mc.player.getYaw();
            currentPitch = mc.player.getPitch();
        }

        if (block) {
            return processBlockMiningRotation(target);
        } else {
            return processPathingRotation(target);
        }
    }

    private static final java.util.Random rng = new java.util.Random();
    private static float planStartYaw, planStartPitch;
    private static float planTargetYaw = Float.NaN, planTargetPitch;
    private static float planErrYaw, planErrPitch;
    private static int planTick, planLen, pitchDelay;
    private static boolean planBlock;

    private static float minJerk(float p) {
        p = MathHelper.clamp(p, 0.0F, 1.0F);
        return p * p * p * (10.0F + p * (-15.0F + 6.0F * p));
    }

    private static void plan(float tYaw, float tPitch, boolean block, boolean human) {
        float dYaw = MathHelper.wrapDegrees(tYaw - currentYaw);
        float dPitch = tPitch - currentPitch;
        float dist = (float) Math.hypot(dYaw, dPitch);
        planStartYaw = currentYaw;
        planStartPitch = currentPitch;
        planTargetYaw = tYaw;
        planTargetPitch = tPitch;
        planTick = 0;
        planBlock = block;
        float fitts = (float) (Math.log(1.0 + dist / 4.0) / Math.log(2.0));
        float base = block ? 2.5F + fitts * 1.35F : 1.5F + fitts * 0.9F;
        if (human) base *= 0.85F + rng.nextFloat() * 0.35F;
        planLen = Math.max(1, Math.min(block ? 12 : 7, Math.round(base)));
        pitchDelay = human && dist > 8.0F ? rng.nextInt(2) : 0;
        if (human && dist > 3.0F) {
            if (block) {
                float under = 0.03F + rng.nextFloat() * 0.07F;
                planErrYaw = -MathHelper.clamp(dYaw * under, -4.0F, 4.0F);
                planErrPitch = -MathHelper.clamp(dPitch * under, -3.0F, 3.0F) + (rng.nextFloat() - 0.5F) * 0.8F;
            } else {
                planErrYaw = (rng.nextFloat() - 0.5F) * Math.min(1.2F, dist * 0.04F);
                planErrPitch = (rng.nextFloat() - 0.5F) * Math.min(2.0F, dist * 0.05F);
            }
        } else {
            planErrYaw = 0.0F;
            planErrPitch = 0.0F;
        }
    }

    private static Rotation humanStep(Rotation target, boolean block) {
        boolean human = AetherealHelper.INSTANCE.isHumanAimEnabled();
        float tYaw = target.getYaw();
        float tPitch = MathHelper.clamp(target.getPitch(), -90.0F, 90.0F);

        if (!block && AetherealHelper.INSTANCE.isPathWeaveEnabled() && isStraightRun5Blocks()) {
            tYaw += (float) Math.sin(mc.player.age * 0.14F) * 1.5F;
        }

        float liveErr = Math.abs(MathHelper.wrapDegrees(tYaw - currentYaw));
        float drift = Float.isNaN(planTargetYaw) ? 999.0F : Math.abs(MathHelper.wrapDegrees(tYaw - planTargetYaw));
        boolean planning = planTick < planLen;
        if (block != planBlock || drift > (block ? 6.0F : 15.0F) || (!planning && liveErr > (block ? 5.0F : 10.0F))) {
            plan(tYaw, tPitch, block, human);
        }

        float wantYaw, wantPitch;
        if (planTick < planLen) {
            planTick++;
            float py = minJerk(planTick / (float) planLen);
            float pp = minJerk((planTick - pitchDelay) / (float) Math.max(1, planLen - pitchDelay));
            float endYaw = planStartYaw + MathHelper.wrapDegrees(tYaw + planErrYaw - planStartYaw);
            wantYaw = planStartYaw + (endYaw - planStartYaw) * py;
            wantPitch = planStartPitch + (tPitch + planErrPitch - planStartPitch) * pp;
        } else {
            planErrYaw *= 0.55F;
            planErrPitch *= 0.6F;
            float follow = block ? 0.55F : 0.7F;
            wantYaw = currentYaw + MathHelper.wrapDegrees(tYaw + planErrYaw - currentYaw) * follow;
            wantPitch = currentPitch + (tPitch + planErrPitch - currentPitch) * (block ? 0.5F : 0.35F);
            if (human) {
                tremorPhase += 0.21F + rng.nextFloat() * 0.05F;
                float amp = block ? 0.10F : 0.06F;
                wantYaw += (float) (Math.sin(tremorPhase * 1.3) + Math.sin(tremorPhase * 3.1) * 0.4) * amp;
                wantPitch += (float) (Math.cos(tremorPhase * 1.7) + Math.sin(tremorPhase * 2.6) * 0.4) * amp * 0.7F;
            }
        }

        float maxStep = block ? 40.0F : 55.0F;
        float dYaw = MathHelper.clamp(MathHelper.wrapDegrees(wantYaw - currentYaw), -maxStep, maxStep);
        float dPitch = MathHelper.clamp(wantPitch - currentPitch, -30.0F, 30.0F);

        float stepYaw = GCDFixer.getFixRotate(dYaw);
        float stepPitch = GCDFixer.getFixRotate(dPitch);
        float gcd = GCDFixer.getGCDValue();
        float restYaw = MathHelper.wrapDegrees(tYaw - currentYaw);
        float restPitch = tPitch - currentPitch;
        if (stepYaw == 0.0F && Math.abs(restYaw) >= gcd * 1.5F && Math.abs(dYaw) > 0.0001F) {
            stepYaw = Math.copySign(gcd, restYaw);
        }
        if (stepPitch == 0.0F && Math.abs(restPitch) >= gcd * 1.5F && Math.abs(dPitch) > 0.0001F) {
            stepPitch = Math.copySign(gcd, restPitch);
        }

        yawVelocity = stepYaw;
        pitchVelocity = stepPitch;
        currentYaw += stepYaw;
        currentPitch = MathHelper.clamp(currentPitch + stepPitch, -90.0F, 90.0F);
        return new Rotation(currentYaw, currentPitch);
    }

    private static Rotation processBlockMiningRotation(Rotation target) {
        return humanStep(target, true);
    }

    private static Rotation processPathingRotation(Rotation target) {
        return humanStep(target, false);
    }

    public static boolean isStraightRun5Blocks() {
        if (mc.player == null || !mc.player.isOnGround()) {
            return false;
        }
        if (mc.player.horizontalCollision || mc.player.isClimbing() || mc.player.isTouchingWater()) {
            return false;
        }

        try {
            IBaritone baritone = BaritoneAPI.getProvider().getPrimaryBaritone();
            if (baritone == null || baritone.getPathingBehavior() == null || !baritone.getPathingBehavior().isPathing()) {
                return false;
            }

            IPathExecutor executor = baritone.getPathingBehavior().getCurrent();
            if (executor == null || executor.getPath() == null) {
                return false;
            }

            List<BetterBlockPos> positions = executor.getPath().positions();
            if (positions == null || positions.size() < 6) {
                return false;
            }

            int curIdx = executor.getPosition();
            if (curIdx < 0 || curIdx >= positions.size() - 1) {
                return false;
            }

            BetterBlockPos p0 = positions.get(curIdx);
            BetterBlockPos p1 = positions.get(curIdx + 1);
            int dx = p1.x - p0.x;
            int dz = p1.z - p0.z;
            int dy = p1.y - p0.y;

            if (dy != 0 || (dx == 0 && dz == 0)) {
                return false;
            }

            int straightCount = 1;
            for (int k = curIdx + 2; k < positions.size(); k++) {
                BetterBlockPos prev = positions.get(k - 1);
                BetterBlockPos curr = positions.get(k);
                if (curr.x - prev.x == dx && curr.z - prev.z == dz && curr.y == prev.y) {
                    straightCount++;
                } else {
                    break;
                }
            }

            for (int k = curIdx; k > 0; k--) {
                BetterBlockPos prev = positions.get(k - 1);
                BetterBlockPos curr = positions.get(k);
                if (curr.x - prev.x == dx && curr.z - prev.z == dz && curr.y == prev.y) {
                    straightCount++;
                } else {
                    break;
                }
            }

            return straightCount >= 5;
        } catch (Throwable t) {
            return false;
        }
    }
}
