package dev.wtfpolar.module.impl.combat.aura.rotation;

import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.module.impl.combat.aura.RotationAura;
import dev.wtfpolar.utils.aura.BodyAimPoints;
import dev.wtfpolar.utils.aura.RayTraceUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.concurrent.ThreadLocalRandom;

public final class UniversalRotation implements RotationAura {
    private final AppleRotation model = new AppleRotation("apple_camera.json", true);
    private final BodyAimPoints points = new BodyAimPoints();
    private LivingEntity locked;
    private float handSpeed, handGain;
    private double noiseYaw, noisePitch, noiseYawTarget, noisePitchTarget;
    private long nextNoise;

    private static final float FLICK_ANGLE = 65F;
    private LivingEntity flickTarget;
    private long reactUntil, flickStart, flickDuration, settleUntil;
    private float flickFromYaw, flickFromPitch, flickOvershoot;
    private boolean flicking;

    public boolean canHitNow() {
        return !flicking && System.currentTimeMillis() >= settleUntil;
    }

    private static float yawTo(Vec3d d) { return (float) Math.toDegrees(Math.atan2(-d.x, d.z)); }
    private static float pitchTo(Vec3d d) { return MathHelper.clamp((float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), -90F, 90F); }

    private static void stepTo(float yaw, float pitch, int timeout) {
        float cy = mc.player.getYaw(), cp = mc.player.getPitch();
        float dy = MathHelper.wrapDegrees(yaw - cy), dp = pitch - cp;
        RotationProcess.update(new Rotation(cy + dy / 0.45F, MathHelper.clamp(cp + dp / 0.45F, -90F, 90F)),
                Math.abs(dy) + 0.01F, Math.abs(dp) + 0.01F,
                (float) ThreadLocalRandom.current().nextDouble(22, 34), (float) ThreadLocalRandom.current().nextDouble(16, 26),
                timeout, 15, false);
    }

    private boolean flick(LivingEntity target) {
        var random = ThreadLocalRandom.current();
        long now = System.currentTimeMillis();
        Vec3d d = points.sample(target).subtract(mc.player.getEyePos());
        float wantYaw = yawTo(d), wantPitch = pitchTo(d);
        float err = (float) Math.hypot(MathHelper.wrapDegrees(wantYaw - mc.player.getYaw()), wantPitch - mc.player.getPitch());
        if (!flicking) {
            if (err < FLICK_ANGLE && flickTarget == target) return false;
            if (err < FLICK_ANGLE) { flickTarget = target; return false; }
            flicking = true;
            flickTarget = target;
            reactUntil = now + random.nextLong(50, 110);
            flickStart = 0;
            return true;
        }
        if (now < reactUntil) {
            stepTo(mc.player.getYaw(), mc.player.getPitch(), 3);
            return true;
        }
        if (flickStart == 0) {
            flickStart = now;
            flickFromYaw = mc.player.getYaw();
            flickFromPitch = mc.player.getPitch();
            flickDuration = (long) MathHelper.clamp(80 + err * 0.75F + random.nextInt(-15, 25), 110, 280);
            flickOvershoot = (float) random.nextDouble(0.0, 0.06);
        }
        float p = MathHelper.clamp((now - flickStart) / (float) flickDuration, 0F, 1F);
        float s = p * p * p * (10 - 15 * p + 6 * p * p);
        s *= 1 + flickOvershoot * (float) Math.sin(Math.PI * p);
        float yaw = flickFromYaw + MathHelper.wrapDegrees(wantYaw - flickFromYaw) * s;
        float pitch = flickFromPitch + (wantPitch - flickFromPitch) * s;
        stepTo(yaw, pitch, 3);
        if (p >= 1F) {
            flicking = false;
            settleUntil = now + random.nextLong(25, 70);
        }
        return true;
    }

    @Override
    public void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack) {
        if (mc.player == null || target == null) return;
        if (flick(target)) {
            locked = null;
            model.reset();
            return;
        }
        if (aura.universalModel.getValue() && model.loadModelAsync() != null) {
            locked = null;
            model.onRotation(aura, target, ranges, canAttack);
            return;
        }
        formula(aura, target);
    }

    private void formula(AttackAura aura, LivingEntity target) {
        var random = ThreadLocalRandom.current();
        if (locked != target) {
            locked = target;
            points.reset();
            handSpeed = (float) random.nextDouble(34, 52);
            handGain = (float) random.nextDouble(0.75, 1.05);
            noiseYaw = noisePitch = noiseYawTarget = noisePitchTarget = 0;
        }

        long now = System.nanoTime();
        if (now >= nextNoise) {
            noiseYawTarget = random.nextGaussian() * 0.55;
            noisePitchTarget = random.nextGaussian() * 0.3;
            nextNoise = now + random.nextLong(180_000_000L, 420_000_000L);
        }
        noiseYaw += (noiseYawTarget - noiseYaw) * 0.25;
        noisePitch += (noisePitchTarget - noisePitch) * 0.25;

        Vec3d point = points.sample(target);
        Vec3d delta = point.subtract(mc.player.getEyePos());
        float yaw = (float) Math.toDegrees(Math.atan2(-delta.x, delta.z));
        float pitch = MathHelper.clamp((float) -Math.toDegrees(Math.atan2(delta.y, Math.hypot(delta.x, delta.z))), -90F, 90F);
        yaw += (float) noiseYaw;
        pitch = MathHelper.clamp(pitch + (float) noisePitch, -90F, 90F);

        float yawError = Math.abs(MathHelper.wrapDegrees(yaw - mc.player.getYaw()));
        float pitchError = Math.abs(pitch - mc.player.getPitch());
        boolean onTarget = RayTraceUtil.rayTraceEntity(mc.player.getYaw(), mc.player.getPitch(), aura.attackRange.getValue(), target);

        float yawSpeed = MathHelper.clamp(3F + yawError * 0.55F * handGain, 2F, handSpeed);
        float pitchSpeed = MathHelper.clamp(2F + pitchError * 0.45F * handGain, 1.5F, handSpeed * 0.65F);
        if (onTarget) {
            yawSpeed = Math.min(yawSpeed, (float) random.nextDouble(2.5, 6));
            pitchSpeed = Math.min(pitchSpeed, (float) random.nextDouble(1.5, 4));
        }
        yawSpeed *= (float) random.nextDouble(0.88, 1.12);
        pitchSpeed *= (float) random.nextDouble(0.88, 1.12);

        RotationProcess.update(new Rotation(yaw, pitch), yawSpeed, pitchSpeed,
                (float) random.nextDouble(22, 34), (float) random.nextDouble(16, 26),
                random.nextInt(2, 5), 15, false);
    }

    @Override
    public long nextAttackDelay() {
        var random = ThreadLocalRandom.current();
        long delay = Math.round(45 + random.nextGaussian() * 22);
        if (random.nextDouble() < 0.08) delay += random.nextLong(80, 200);
        return Math.max(0, Math.min(260, delay));
    }

    public void reset() {
        model.reset();
        flicking = false;
        flickTarget = null;
        locked = null;
        points.reset();
    }
}
