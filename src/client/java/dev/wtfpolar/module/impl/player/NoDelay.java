package dev.wtfpolar.module.impl.player;

import dev.wtfpolar.manager.event_impl.EventUpdate;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.utils.other.Instance;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;

@ModuleInfo(
        name = "No Delay",
        category = Category.PLAYER,
        desc = "Убирает задержки"
)
public class NoDelay extends Module {

    public static NoDelay get() {
        return Instance.get(NoDelay.class);
    }

    public BooleanSetting jump = new BooleanSetting(this, "Прыжок", true);
    public BooleanSetting expBottle = new BooleanSetting(this, "Пузырёк опыта", true);

    @EventHandler
    private void onUpdate(EventUpdate event) {
        if (mc.player == null)
            return;

        if (expBottle.getValue() && (mc.player.getMainHandStack().isOf(Items.EXPERIENCE_BOTTLE)
                || mc.player.getOffHandStack().isOf(Items.EXPERIENCE_BOTTLE))) {
            mc.player.getItemCooldownManager().remove(Registries.ITEM.getId(Items.EXPERIENCE_BOTTLE));
            resetCooldown();
        }
    }

    private void resetCooldown() {
        try {
            java.lang.reflect.Field f = net.minecraft.client.MinecraftClient.class.getDeclaredField("itemUseCooldown");
            f.setAccessible(true);
            f.setInt(mc, 0);
        } catch (Exception e) {
            try {

                java.lang.reflect.Field f = net.minecraft.client.MinecraftClient.class.getDeclaredField("field_1752");
                f.setAccessible(true);
                f.setInt(mc, 0);
            } catch (Exception ex) {

            }
        }
    }
}
