package dev.wtfpolar.module.impl.display.interfaceimpl;

import dev.wtfpolar.module.api.settings.impl.DragSetting;
import dev.wtfpolar.module.impl.display.InterFace;
import dev.wtfpolar.utils.annotation.IMinecraft;

public interface element extends IMinecraft {

    void onRender(DragSetting dragSetting, InterFace interFace);

}
