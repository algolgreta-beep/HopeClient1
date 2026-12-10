package dev.wtfpolar.module.impl.render;

import net.minecraft.entity.EntityType;
import dev.wtfpolar.cosmetic.PioneerMaskRenderer;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;

@ModuleInfo(
        name = "Pioneer",
        desc = "Маска хуесоса на мобах",
        category = Category.RENDER
)
public class Pioneer extends Module {

    private static Pioneer instance;

    private final MultiBooleanSetting targets = new MultiBooleanSetting(
            this,
            "На кому показывать",
            new BooleanSetting("Овца", true),
            new BooleanSetting("Свинья", true),
            new BooleanSetting("Корова", true)
    );

    public Pioneer() {
        instance = this;
    }

    public static Pioneer get() {
        return instance;
    }

    public boolean isTarget(EntityType<?> type) {
        if (type == EntityType.SHEEP) return targets.getValue("овца");
        if (type == EntityType.PIG) return targets.getValue("свинья");
        if (type == EntityType.COW) return targets.getValue("корова");
        return false;
    }

    @Override
    protected void onEnable() {
        PioneerMaskRenderer.ensureLoaded();
    }
}
