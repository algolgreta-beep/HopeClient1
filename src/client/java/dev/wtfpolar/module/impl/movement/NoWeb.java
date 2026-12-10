package dev.wtfpolar.module.impl.movement;

import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.utils.aura.AuraUtil;

@ModuleInfo(
        name = "No Web",
        desc = "хуй знает как обяснить что оно делает",
        category = Category.MOVEMENT
)
public class NoWeb extends Module {

    @EventHandler
    public void onEvent(EventUpdate e) {
        if (!AuraUtil.nullCheck() && AuraUtil.isPlayerInWeb()) {
            double[] speed = AuraUtil.calculateDirection(0.5F);

            mc.player.setVelocity(speed[0],mc.options.jumpKey.isPressed() ? 1.2 : mc.options.sneakKey.isPressed() ? -2 : 0,speed[1]);
        }
    }
}
