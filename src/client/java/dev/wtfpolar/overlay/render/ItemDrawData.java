package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.util.ItemDrawOptions;

import net.minecraft.item.ItemStack;

public record ItemDrawData(ItemStack stack, float x, float y, float size, ItemDrawOptions options, int seed) {
   public ItemDrawData(ItemStack itemStack, float value, float value2, float value3) {
      this(itemStack, value, value2, value3, ItemDrawOptions.defaults(), 0);
   }

   public ItemDrawData {
      stack = stack == null ? ItemStack.EMPTY : stack;
      options = options == null ? ItemDrawOptions.defaults() : options;
   }

   public boolean visible() {
      return !this.stack.isEmpty() && this.size > 0.0F && this.options.alpha() > 0.0F && this.options.color() >>> 24 != 0;
   }
}
