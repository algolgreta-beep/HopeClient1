package dev.wtfpolar.overlay.util;

import dev.wtfpolar.overlay.module.misc.YTMODEModule;

import net.minecraft.client.render.item.ItemRenderState.Glint;
import net.minecraft.item.ItemStack;

public enum GlintMode {
   AUTO,
   OFF,
   ON;

   boolean shouldRender(ItemStack itemStack, Glint glint) {
      return this.shouldRender(itemStack, glint != Glint.NONE);
   }

   public boolean shouldRender(ItemStack itemStack, boolean flag) {
      if (YTMODEModule.getInstance().isEnabled()) {
         return false;
      }

      return switch (this) {
         case AUTO -> itemStack != null && (itemStack.hasGlint() || flag);
         case OFF -> false;
         case ON -> true;
      };
   }
}
