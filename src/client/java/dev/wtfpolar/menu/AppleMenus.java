package dev.wtfpolar.menu;

import net.minecraft.client.gui.screen.Screen;

public final class AppleMenus {
   private AppleMenus() {
   }

   public static boolean isOpen(Screen screen) {
      return screen instanceof AppleScreenBase || screen instanceof AppleGameMenuScreen
         || screen instanceof dev.wtfpolar.screen.AppleAutoBuyScreen || screen instanceof dev.wtfpolar.screen.AutoBuyFiltersScreen;
   }
}
