package dev.wtfpolar.module.impl.utils;

import net.minecraft.item.Item;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.other.Instance;

@ModuleInfo(
        name = "Item Scroller",
        desc = "Помогает скролить предметы",
        category = Category.OTHER
)
public class ItemScroller extends Module {

    public static ItemScroller getInstance() {
        return Instance.get(ItemScroller.class);
    }

    public SliderSetting delay = new SliderSetting(this,"Задержка",50,0,100,1);

}
