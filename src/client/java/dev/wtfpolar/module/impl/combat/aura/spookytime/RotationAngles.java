package dev.wtfpolar.module.impl.combat.aura.spookytime;
public record RotationAngles(float yaw,float pitch) {
 public float getYaw(){return yaw;}
 public float getPitch(){return pitch;}
 public net.minecraft.util.math.Vec3d toDirection(){return SpookyTimeGeometry.directionFromAngles(yaw,pitch);}
}
