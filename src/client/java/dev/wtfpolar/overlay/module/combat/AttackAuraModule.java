package dev.wtfpolar.overlay.module.combat;

import dev.wtfpolar.overlay.setting.MultiChoiceSetting;
import net.minecraft.entity.LivingEntity;
import dev.wtfpolar.module.impl.combat.AttackAura;

public final class AttackAuraModule {
   private static final AttackAuraModule INSTANCE = new AttackAuraModule();
   public final MultiChoiceSetting multiChoiceSetting = new MultiChoiceSetting("Targets", "");

   private AttackAuraModule() {
   }

   public static AttackAuraModule getInstance() {
      return INSTANCE;
   }

   public boolean isEnabled() {
      try {
         AttackAura aura = AttackAura.get();
         return aura != null && aura.isEnabled();
      } catch (Throwable ignored) {
         return false;
      }
   }

   public LivingEntity getTarget() {
      return AttackAura.target;
   }

   public boolean isSilent() {
      return false;
   }

   public double getRange() {
      return 3.0;
   }
}
