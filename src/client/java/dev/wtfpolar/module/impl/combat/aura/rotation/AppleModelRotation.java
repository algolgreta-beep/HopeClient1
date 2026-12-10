package dev.wtfpolar.module.impl.combat.aura.rotation;

import net.minecraft.util.math.MathHelper;
import dev.wtfpolar.manager.rotation.Rotation;
import dev.wtfpolar.manager.rotation.RotationProcess;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.aura.GCDUtil;

final class AppleModelRotation implements IMinecraft {
    private AppleModelRotation() {}

    static void apply(Rotation target) {
        if (mc.player == null || RotationProcess.currentPriority > 15) return;
        float yaw = mc.player.getYaw();
        float pitch = mc.player.getPitch();
        float headYaw = mc.player.headYaw;
        RotationProcess.update(new Rotation(yaw, pitch), 0, 0, 45, 45, 1, 15, false);
        RotationProcess.targetRotation = target;
        RotationProcess.currentYawSpeed = 360;
        RotationProcess.currentPitchSpeed = 360;
        float yawDelta = MathHelper.wrapDegrees(target.yaw - yaw);
        float pitchDelta = target.pitch - pitch;
        float yawLimit = Math.min(Math.abs(yawDelta), 360);
        float pitchLimit = Math.min(Math.abs(pitchDelta), 360);
        mc.player.setYaw(mc.player.headYaw = headYaw
                + GCDUtil.getSensitivity(MathHelper.clamp(yawDelta, -yawLimit, yawLimit)));
        mc.player.setPitch(MathHelper.clamp(pitch
                + GCDUtil.getSensitivity(MathHelper.clamp(pitchDelta, -pitchLimit, pitchLimit)), -90, 90));
        RotationProcess.idleTicks = 0;
    }
}
