package dev.wtfpolar.module.impl.combat;

import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.AttackEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;

@ModuleInfo(
        name = "No Friend Damage",
        desc = "Убирает удары по друзьям",
        category = Category.COMBAT
)
public class NoFriendDamage extends Module {

    @EventHandler
    public void onEvent(AttackEvent event) {

        if(Client.get().friendManager().isFriend(event.getTarget().getName().getString())) {
            event.cancel();
        }

    }

}
