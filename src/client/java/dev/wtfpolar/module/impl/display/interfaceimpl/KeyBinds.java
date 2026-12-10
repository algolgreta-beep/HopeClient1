package dev.wtfpolar.module.impl.display.interfaceimpl;

import net.minecraft.client.gui.screen.ChatScreen;
import dev.wtfpolar.Client;
import dev.wtfpolar.module.api.Module;
import dev.wtfpolar.module.api.settings.impl.DragSetting;
import dev.wtfpolar.module.impl.display.InterFace;
import dev.wtfpolar.utils.math.Keyboard;
import java.util.List;

public class KeyBinds implements element {
    @Override
    public void onRender(DragSetting drag, InterFace settings) {
        float scale = settings.sizeHud.getValue();
        List<Module> modules = Client.get().moduleManager().values().stream()
                .filter(module -> module.isEnabled() && module.getKey() > 0
                        && !(module instanceof dev.wtfpolar.module.impl.display.ClickGui))
                .toList();
        drag.active = !modules.isEmpty() || mc.currentScreen instanceof ChatScreen;
        if (!drag.active) return;
        float leftWidth = 0, rightWidth = 0;
        for (Module module : modules) {
            leftWidth = Math.max(leftWidth, DeluxePanelRenderer.chipWidth(Keyboard.keyName(module.getKey()), scale, 8));
            rightWidth = Math.max(rightWidth, DeluxePanelRenderer.chipWidth(module.getName(), scale, 0));
        }
        float width = Math.max(DeluxePanelRenderer.headerWidth("Hotkeys", scale), leftWidth + 2F * scale + rightWidth);
        float x = drag.position.x, y = drag.position.y;
        boolean blur = true;
        DeluxePanelRenderer.header(x, y, width, "Hotkeys", "hud_keybinds", scale, blur);
        y += 15F * scale;
        for (Module module : modules) {
            DeluxePanelRenderer.chip(x, y, leftWidth, Keyboard.keyName(module.getKey()), "hud_keybinds", scale, blur);
            DeluxePanelRenderer.chip(x + leftWidth + 2F * scale, y,
                    Math.max(rightWidth, width - leftWidth - 2F * scale), module.getName(), null, scale, blur);
            y += (DeluxePanelRenderer.ROW_HEIGHT + DeluxePanelRenderer.ROW_GAP) * scale;
        }
        drag.size.set(width, Math.max(13F * scale, y - drag.position.y - 2F * scale));
    }
}
