package dev.wtfpolar.manager.rotation;

import net.minecraft.util.math.MathHelper;

import java.util.concurrent.ThreadLocalRandom;

public final class HumanAim {

	private float velYaw;
	private float velPitch;
	private float noiseYaw;
	private float noisePitch;
	private float overYaw;
	private float overPitch;
	private float gain;
	private float maxSpeed;
	private float accel;
	private Rotation lastTarget;

	public HumanAim() {
		newProfile();
	}

	public void reset() {
		velYaw = 0f;
		velPitch = 0f;
		overYaw = 0f;
		overPitch = 0f;
		lastTarget = null;
	}

	private void newProfile() {
		ThreadLocalRandom r = ThreadLocalRandom.current();
		gain = 0.28f + r.nextFloat() * 0.17f;
		maxSpeed = 20f + r.nextFloat() * 18f;
		accel = 6f + r.nextFloat() * 7f;
	}

	public Rotation step(Rotation current, Rotation target) {
		ThreadLocalRandom r = ThreadLocalRandom.current();

		if (lastTarget == null || lastTarget.getDelta(target) > 12f) {
			newProfile();
			float dy = MathHelper.wrapDegrees(target.yaw - current.yaw);
			float dp = target.pitch - current.pitch;
			float big = (float) Math.hypot(dy, dp);
			if (big > 35f && r.nextFloat() < 0.7f) {
				float k = (1.5f + r.nextFloat() * Math.min(4.5f, big * 0.06f)) / big;
				overYaw = dy * k;
				overPitch = dp * k * 0.6f;
			} else {
				overYaw = 0f;
				overPitch = 0f;
			}
		}
		lastTarget = target;

		float goalYaw = target.yaw + overYaw;
		float goalPitch = target.pitch + overPitch;
		float dy = MathHelper.wrapDegrees(goalYaw - current.yaw);
		float dp = goalPitch - current.pitch;
		float dist = (float) Math.hypot(dy, dp);

		if ((overYaw != 0f || overPitch != 0f) && dist < 1.8f) {
			overYaw = 0f;
			overPitch = 0f;
		}

		float wantYaw = dy * gain;
		float wantPitch = dp * gain * 0.85f;
		float want = (float) Math.hypot(wantYaw, wantPitch);
		if (want > maxSpeed) {
			wantYaw *= maxSpeed / want;
			wantPitch *= maxSpeed / want;
		}

		velYaw += MathHelper.clamp(wantYaw - velYaw, -accel, accel);
		velPitch += MathHelper.clamp(wantPitch - velPitch, -accel * 0.8f, accel * 0.8f);

		float amp = 0.05f + Math.min(dist, 30f) * 0.008f;
		noiseYaw += -noiseYaw * 0.3f + (float) r.nextGaussian() * amp;
		noisePitch += -noisePitch * 0.3f + (float) r.nextGaussian() * amp * 0.7f;

		float yaw = current.yaw + velYaw + noiseYaw;
		float pitch = MathHelper.clamp(current.pitch + velPitch + noisePitch, -90f, 90f);
		return new Rotation(yaw, pitch);
	}
}
