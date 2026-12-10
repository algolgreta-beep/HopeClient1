package dev.wtfpolar.module.impl.movement;

import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.impl.combat.AttackAura;

import dev.wtfpolar.module.impl.combat.TriggerBot;
import dev.wtfpolar.utils.aura.TriggerUAttack;
import dev.wtfpolar.utils.aura.UAttack;
import dev.wtfpolar.utils.other.Instance;

@ModuleInfo(
        name = "Sprint",
        desc = "Автоматический спринт",
        category = Category.MOVEMENT
)
public class Sprint extends Module {

    public static Sprint get() {
        return Instance.get(Sprint.class);
    }

    public int tick;

    @EventHandler
    public void onEvent(WorldLoadEvent e) {
        tick += 4;
    }

    @EventHandler
    public void onEvent(EventUpdate eventUpdate) {
        if (mc.player == null || mc.world == null) {
            return;
        }

        if(!mc.player.isAlive()) {
            tick += 2;
        }

        if (tick != 0) {
            mc.player.setSprinting(false);
            mc.options.sprintKey.setPressed(false);
            tick--;
            return;
        }


        boolean horizontal = mc.player.horizontalCollision && !mc.player.collidedSoftly;
        boolean sneaking = mc.player.isSneaking() && !mc.player.isSwimming();
        boolean canSprint = !horizontal && mc.player.forwardSpeed > 0;
        if (sneaking)
            return;

        mc.options.sprintKey.setPressed(true);

    }
    @Override
    public void onDisable() {
        super.onDisable();

        if (mc.player != null) {
            mc.player.setSprinting(false);
        }
    }

}
