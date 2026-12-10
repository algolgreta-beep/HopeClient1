package dev.wtfpolar.module.impl.combat.aura;

import net.minecraft.entity.LivingEntity;
import dev.wtfpolar.module.impl.combat.AttackAura;
import dev.wtfpolar.utils.annotation.IMinecraft;

import java.util.concurrent.ThreadLocalRandom;

public interface RotationAura extends IMinecraft {

    void onRotation(AttackAura aura, LivingEntity target, float[] ranges, boolean canAttack);

    default long nextAttackDelay() {
        return ThreadLocalRandom.current().nextLong(0L, 81L);
    }

}
