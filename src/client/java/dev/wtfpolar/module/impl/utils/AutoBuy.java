package dev.wtfpolar.module.impl.utils;

import net.minecraft.network.packet.s2c.play.GameMessageS2CPacket;
import dev.wtfpolar.autobuy.logic.AnLogic;
import dev.wtfpolar.manager.event_impl.EventKey;
import dev.wtfpolar.manager.event_impl.EventPacket;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BindSetting;
import dev.wtfpolar.screen.AutoBuyScreen;
import dev.wtfpolar.utils.other.Instance;

@ModuleInfo(name = "Auto Buy", category = Category.PVE, desc = "Автоматическая покупка предметов с аукциона")
public class AutoBuy extends Module {

    public final BindSetting menuBind = new BindSetting(this, "Меню автобая", 344);

    public static AutoBuy get() {
        return Instance.get(AutoBuy.class);
    }

    @Override
    protected void onEnable() {
        if (!AnLogic.isEnabled()) {
            AnLogic.toggle();
        }
        super.onEnable();
    }

    @Override
    protected void onDisable() {
        if (AnLogic.isEnabled()) {
            AnLogic.toggle();
        }
        super.onDisable();
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (!isEnabled() || mc.player == null) {
            return;
        }
        AnLogic.update();
    }

    @EventHandler
    public void onPacket(EventPacket event) {
        if (!event.isSend() && event.getPacket() instanceof GameMessageS2CPacket message) {
            AnLogic.onChatMessage(message.content().getString());
        }
    }

    @EventHandler
    public void onKey(EventKey event) {
        int key = menuBind.get();
        if (key == -1 || mc.player == null || mc.currentScreen != null || event.getKey() != key) {
            return;
        }
        mc.setScreen(new AutoBuyScreen(null));
    }

    public void openMenu() {
        if (!(mc.currentScreen instanceof AutoBuyScreen)) {
            mc.setScreen(new AutoBuyScreen(mc.currentScreen));
        }
    }
}
