package dev.wtfpolar.module.impl.combat.aura.spookytime;
import dev.wtfpolar.module.impl.combat.aura.RotationAura;
import dev.wtfpolar.module.impl.combat.AttackAura;
import net.minecraft.entity.LivingEntity;
public final class SpookyTimeRotation implements RotationAura {
 private final TimedAuraRotation timed=new TimedAuraRotation();
 private LivingEntity last;
 public void reset(){timed.reset();last=null;}
 public long nextAttackDelay(){return 0;}
 public void onRotation(AttackAura aura,LivingEntity target,float[] ranges,boolean canAttack){
  if(last!=target){reset();last=target;}
  timed.update(target,canAttack,aura.attackRange.getValue());
 }
}
