package dev.wtfpolar.overlay.util;

import net.minecraft.item.ItemStack;

public interface ItemCooldownAccess {
   int remainingCooldownTicks(ItemStack itemStack);

   void wipeAllCooldowns();
}
