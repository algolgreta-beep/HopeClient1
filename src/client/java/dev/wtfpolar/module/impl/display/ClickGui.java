package dev.wtfpolar.module.impl.display;

import org.lwjgl.glfw.GLFW;
import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.EventKey;
import dev.wtfpolar.manager.events.orbit.EventHandler;
import dev.wtfpolar.module.api.Category;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.ModuleInfo;
import dev.wtfpolar.module.api.settings.impl.BooleanSetting;
import dev.wtfpolar.module.api.settings.impl.MultiBooleanSetting;
import dev.wtfpolar.module.api.settings.impl.SliderSetting;
import dev.wtfpolar.module.api.settings.impl.ModeSetting;

@ModuleInfo(
        name = "Click Gui",
        category = Category.RENDER,
        key = GLFW.GLFW_KEY_RIGHT_SHIFT,
        desc = "Позволяет настроить вид GUI клиента",
        autoEnabled = true,
        allowDisable = false
)
public class ClickGui extends Module {
    public MultiBooleanSetting effect = new MultiBooleanSetting(this, "Эффекты",
            new BooleanSetting("Размывать фон", true));

    public ModeSetting style = new ModeSetting(this, "Вкладка", "Apple", "Dropdown");

    public SliderSetting size = new SliderSetting(this,"Размер",1.0F,0.5F,1.5F,0.1F).setVisible(() -> false);
    public BooleanSetting blur = new BooleanSetting(this, "Блюр", true);
    public SliderSetting blurDark = new SliderSetting(this, "Затемнение", 0.32F, 0.0F, 0.75F, 0.01F)
            .setVisible(() -> blur.getValue());
    public ModeSetting theme = new ModeSetting(this, "Тема",
            java.util.Arrays.stream(dev.wtfpolar.manager.Theme.values()).map(dev.wtfpolar.manager.Theme::getName).toArray(String[]::new));

    public ClickGui() {
        theme.onAction(this::applyTheme);
    }

    public void applyTheme() {
        for (var choice : dev.wtfpolar.manager.Theme.values()) {
            if (choice.getName().equals(theme.getValue())) {
                dev.wtfpolar.screen.Menu.selectedTheme = choice;
                dev.wtfpolar.screen.Menu.preSelectedTheme = choice;
                Client.get().guiManager().setGuiTheme(choice);
                break;
            }
        }
    }

    private dev.wtfpolar.screen.dropdown.DropdownGui dropdown;

    private dev.wtfpolar.screen.dropdown.DropdownGui dropdown() {
        if (dropdown == null) dropdown = new dev.wtfpolar.screen.dropdown.DropdownGui();
        return dropdown;
    }

    @EventHandler
    public void onKey(EventKey event) {
        if (event.getKey() == getKey()) {
            if (mc.currentScreen != null) return;
            if (style.is("Dropdown")) mc.setScreen(dropdown());
            else dev.wtfpolar.gui.AppleRuntime.open();
        }
    }
}
