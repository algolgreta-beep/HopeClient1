package dev.wtfpolar.overlay.module.player;

import dev.wtfpolar.overlay.setting.BooleanSetting;
import net.minecraft.item.ItemStack;

public final class UseTrackerModule {
   private static final UseTrackerModule INSTANCE = new UseTrackerModule();
   public final BooleanSetting booleanSetting = new BooleanSetting("Счётчик стрел", "", false);

   private UseTrackerModule() {
   }

   public static UseTrackerModule getInstance() {
      return INSTANCE;
   }

   public boolean isEnabled() {
      return false;
   }

   public int useTicks() {
      return 0;
   }

   public ItemStack activeStack() {
      return ItemStack.EMPTY;
   }
}
