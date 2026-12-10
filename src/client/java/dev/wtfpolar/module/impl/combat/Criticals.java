package dev.wtfpolar.module.impl.combat;

import dev.wtfpolar.manager.event_impl.AttackEvent;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.other.Instance;

@ModuleInfo(
        name = "Criticals",
        desc = "ЗАЛУПА ХУЕВО ВОКРАЕТ",
        category = Category.COMBAT
)
public class Criticals extends Module {

    public static Criticals getInstance() {
        return Instance.get(Criticals.class);
    }
    @EventHandler
    public void onEvent(EventUpdate e) {
        if (mc.player != null
                && mc.player.getAttackCooldownProgress(2.0F) >= 1.0F
                && mc.player.isOnGround()
                && AttackAura.target != null ) {

            mc.player.setVelocity(
                    mc.player.getVelocity().x,
                    0.04,
                    mc.player.getVelocity().z
            );

            mc.player.velocityDirty = true;
        }
    }

    public boolean canCritical() {
        return this.isEnabled() && mc.player.fallDistance <= 0.0F && !mc.player.isOnGround();
    }

}
