package dev.wtfpolar.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.GameOptionsScreen;
import net.minecraft.client.gui.screen.option.KeybindsScreen;
import net.minecraft.client.gui.screen.option.LanguageOptionsScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import dev.wtfpolar.menu.AppleMenuScreen;
import dev.wtfpolar.menu.AppleKeybindsScreen;
import dev.wtfpolar.menu.AppleLanguageScreen;
import dev.wtfpolar.menu.AppleOptionsScreen;
import dev.wtfpolar.menu.AppleWrappedOptionsScreen;
import dev.wtfpolar.menu.AppleServersScreen;
import dev.wtfpolar.menu.AppleWorldsScreen;

@Mixin(MinecraftClient.class)
public class MultiplayerScreenRedirectMixin {
    @ModifyVariable(method = "setScreen", at = @At("HEAD"), argsOnly = true)
    private Screen apple$customScreens(Screen screen) {
        if (screen == null || AppleMenuScreen.disabled) {
            return screen;
        }
        if (screen.getClass() == net.minecraft.client.gui.screen.GameMenuScreen.class
                && ((net.minecraft.client.gui.screen.GameMenuScreen) screen).shouldShowMenu() && !AppleOptionsScreen.vanilla) {
            return new dev.wtfpolar.menu.AppleGameMenuScreen((net.minecraft.client.gui.screen.GameMenuScreen) screen);
        }
        if (screen.getClass() == OptionsScreen.class && !AppleOptionsScreen.vanilla) {
            return new AppleOptionsScreen(((MinecraftClient) (Object) this).currentScreen);
        }
        if (screen instanceof GameOptionsScreen options && !(screen instanceof OptionsScreen) && !AppleOptionsScreen.vanilla) {
            if (screen instanceof LanguageOptionsScreen) return new AppleLanguageScreen(options.parent);
            if (screen instanceof KeybindsScreen) return new AppleKeybindsScreen(options.parent);
            return new AppleWrappedOptionsScreen(screen);
        }
        if (AppleServersScreen.vanilla) {
            return screen;
        }
        if (screen.getClass() == MultiplayerScreen.class) {
            return new AppleServersScreen(new AppleMenuScreen());
        }
        if (screen.getClass() == SelectWorldScreen.class) {
            return new AppleWorldsScreen(new AppleMenuScreen());
        }
        return screen;
    }
}
