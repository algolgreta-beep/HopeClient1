package dev.wtfpolar.module.impl.display.hud;

import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.utils.other.Instance;

@ModuleInfo(name = "Hud", desc = "Новый худ: ватермарка, хоткеи, зелья, стафф, бинды, музыка и уведомления", category = Category.RENDER)
public class Hud extends Module {
    public final MultiBooleanSetting elements = new MultiBooleanSetting(this, "Элементы",
            new BooleanSetting("Ватермарка", true),
            new BooleanSetting("Хоткеи", true),
            new BooleanSetting("Броня", true),
            new BooleanSetting("Таргет худ", true),
            new BooleanSetting("Зелья", true),
            new BooleanSetting("Кулдауны", true),
            new BooleanSetting("Инвентарь", false),
            new BooleanSetting("Стафф", true),
            new BooleanSetting("Бинды предметов", true),
            new BooleanSetting("Музыка", true),
            new BooleanSetting("Ведомости", true),
            new BooleanSetting("Уведомления", true));

    public final MultiBooleanSetting watermark = new MultiBooleanSetting(this, "Ватермарка",
            new BooleanSetting("FPS", true),
            new BooleanSetting("Пинг", true),
            new BooleanSetting("BPS", true),
            new BooleanSetting("TPS", false),
            new BooleanSetting("Время", true),
            new BooleanSetting("Координаты", true),
            new BooleanSetting("Ник", false))
            .setVisible(() -> on("Ватермарка"));

    public final BooleanSetting onlyActiveBinds = new BooleanSetting(this, "Хоткеи: только включённые", true)
            .setVisible(() -> on("Хоткеи"));

    public final MultiBooleanSetting notify = new MultiBooleanSetting(this, "Уведомления о",
            new BooleanSetting("Функциях", true),
            new BooleanSetting("Конце зелья", true),
            new BooleanSetting("Зелье закончилось", true))
            .setVisible(() -> on("Уведомления"));

    public final SliderSetting warnSeconds = new SliderSetting(this, "Предупреждать за, сек", 6.0F, 1.0F, 30.0F, 1.0F)
            .setVisible(() -> on("Уведомления"));

    public final ModeSetting backgroundMode = new ModeSetting(this, "Фон", "Блюр", "Liquid Glass");
    public final SliderSetting background = new SliderSetting(this, "Прозрачность фона", 0.6F, 0.0F, 1.0F, 0.02F);
    public final SliderSetting effectStrength = new SliderSetting(this, "Сила эффекта", 1.0F, 0.0F, 2.0F, 0.05F);

    private static Hud instance;

    public static Hud get() {
        if (instance == null) {
            try {
                instance = Instance.get(Hud.class);
            } catch (Throwable ignored) {
                return null;
            }
        }
        return instance;
    }

    public static boolean active() {
        Hud hud = get();
        return hud != null && hud.isEnabled();
    }

    public boolean on(String element) {
        return this.elements.getValue(element);
    }

    static float density() {
        Hud hud = get();
        return hud == null ? 0.6F : hud.background.getValue();
    }

    static boolean glass() {
        Hud hud = get();
        return hud != null && hud.backgroundMode.is("Liquid Glass");
    }

    static float strength() {
        Hud hud = get();
        return hud == null ? 1.0F : hud.effectStrength.getValue();
    }
}
