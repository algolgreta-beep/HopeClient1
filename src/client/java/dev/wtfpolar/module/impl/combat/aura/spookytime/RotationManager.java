package dev.wtfpolar.module.impl.combat.aura.spookytime;
import dev.wtfpolar.manager.rotation.*;
import net.minecraft.util.math.MathHelper;
public final class RotationManager implements dev.wtfpolar.utils.annotation.IMinecraft {
 private static final RotationManager INSTANCE=new RotationManager();
 public enum ReturnMode { SmoothFast, Empty }
 public static RotationManager getInstance(){return INSTANCE;}
 public void rotate(RotationAngles angles,RotationSpeed speed,ReturnMode mode) {
  if(mc.player==null || RotationProcess.currentPriority>15)return;
  float yaw=mc.player.getYaw(),pitch=mc.player.getPitch();
  RotationProcess.update(new Rotation(yaw,pitch),0,0,speed.returnYaw(),speed.returnPitch(),2,15,false);
  float dy=MathHelper.wrapDegrees(angles.yaw()-yaw),dp=angles.pitch()-pitch;
  mc.player.setYaw(yaw+SpookyTimeMath.quantizeMouseDelta(MathHelper.clamp(dy,-speed.yaw(),speed.yaw())));
  mc.player.headYaw=mc.player.getYaw();
  mc.player.setPitch(MathHelper.clamp(pitch+SpookyTimeMath.quantizeMouseDelta(MathHelper.clamp(dp,-speed.pitch(),speed.pitch())),-90,90));
 }
}
