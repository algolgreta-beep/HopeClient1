package dev.wtfpolar.module.impl.render;

import dev.wtfpolar.manager.event_impl.GlassHandsRenderEvent;
import dev.wtfpolar.manager.event_impl.WorldLoadEvent;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.ColorSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.colors.ColorUtil;
import dev.wtfpolar.utils.render.ShaderHandsRenderer;

@ModuleInfo(name = "Shader Hands", category = Category.RENDER, desc = "Шейдер на руках: стекло, огонь, неон, голограмма, космос")
public class ShaderHands extends Module {

    private static ShaderHands instance;

    public final ModeSetting mode = new ModeSetting(this, "Режим", "Стекло", "Огонь", "Неон", "Голограмма", "Космос");
    public final ModeSetting colorMode = new ModeSetting(this, "Цвет", "Тема", "Свой", "Натуральный");
    public final ColorSetting color = new ColorSetting(this, "Свой цвет", 0xFF7AD7FF)
            .setVisible(() -> colorMode.is("Свой"));
    public final SliderSetting power = new SliderSetting(this, "Сила", 0.7f, 0.1f, 1.0f, 0.05f);

    public ShaderHands() {
        instance = this;
    }

    public static ShaderHands getInstance() {
        return instance;
    }

    @Override
    protected void onDisable() {
        ShaderHandsRenderer.get().close();
    }

    @EventHandler
    public void onWorldLoad(WorldLoadEvent e) {
        ShaderHandsRenderer.get().close();
    }

    @EventHandler
    public void onHands(GlassHandsRenderEvent e) {
        if (!isEnabled()) return;
        ShaderHandsRenderer r = ShaderHandsRenderer.get();
        if (e.getPhase() == GlassHandsRenderEvent.Phase.PRE) {
            r.captureBefore();
        } else if (e.getPhase() == GlassHandsRenderEvent.Phase.POST) {
            r.renderAfter(modeIndex(), rgb(), power.getValue(), colorMode.is("Натуральный"));
        }
    }

    private int modeIndex() {
        if (mode.is("Огонь")) return 1;
        if (mode.is("Неон")) return 2;
        if (mode.is("Голограмма")) return 3;
        if (mode.is("Космос")) return 4;
        return 0;
    }

    private int rgb() {
        if (colorMode.is("Свой")) return color.getValue() & 0xFFFFFF;
        if (colorMode.is("Натуральный")) return mode.is("Огонь") ? 0xFF8026 : 0xBFE6FF;
        return ColorUtil.getClientColor1(1) & 0xFFFFFF;
    }
}
