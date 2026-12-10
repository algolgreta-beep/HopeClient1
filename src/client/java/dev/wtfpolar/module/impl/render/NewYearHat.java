package dev.wtfpolar.module.impl.render;

import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;

@ModuleInfo(
        name = "New Year Hat",
        desc = "Новогодняя шапка с помпоном",
        category = Category.RENDER,
        autoEnabled = true
)
public class NewYearHat extends Module {

    public final SliderSetting speed = new SliderSetting(this, "Скорость анимации", 1.0F, 0.2F, 3.0F, 0.1F);
    public final SliderSetting scale = new SliderSetting(this, "Размер", 1.0F, 0.6F, 1.8F, 0.05F);
    public final BooleanSetting onlySelf = new BooleanSetting(this, "Только на себя", false);

    private static NewYearHat instance;

    public NewYearHat() {
        instance = this;
    }

    public static NewYearHat get() {
        return instance;
    }
}
