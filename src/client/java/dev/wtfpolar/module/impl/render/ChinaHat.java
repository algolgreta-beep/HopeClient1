package dev.wtfpolar.module.impl.render;

import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.other.Instance;

@ModuleInfo(
        name = "China Hat",
        desc = "Китайская шляпа",
        category = Category.RENDER
)
public class ChinaHat extends Module {

    public final SliderSetting opacity = new SliderSetting(this, "Прозрачность", 80.0F, 0.0F, 100.0F, 1.0F);
    public final SliderSetting flowSpeed = new SliderSetting(this, "Скорость переливания", 1.0F, 0.2F, 4.0F, 0.1F);

    public static ChinaHat getInstance() {
        return Instance.get(ChinaHat.class);
    }

}