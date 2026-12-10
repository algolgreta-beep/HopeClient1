package dev.wtfpolar.module.impl.combat;

import net.minecraft.network.packet.s2c.play.PlayerPositionLookS2CPacket;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import net.minecraft.network.packet.s2c.play.UpdateSelectedSlotS2CPacket;

@ModuleInfo(
        name = "No Slot Change",
        desc = "Запрещает серверу свапать предметы",
        category = Category.COMBAT
)
public class NoSlotChange extends Module {

    @EventHandler
    public void onEvent(EventPacket e) {

        if (e.getPacket() instanceof UpdateSelectedSlotS2CPacket) {
            e.setCancelled(true);
        }

    }

}
