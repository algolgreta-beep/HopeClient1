package dev.wtfpolar.overlay.ui.hud;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.tag.ItemTags;
import dev.wtfpolar.module.impl.player.ClickHelper;
import dev.wtfpolar.overlay.event.HudRenderEvent;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.util.GuiScale;

public final class ArrowCountHud {
   private ArrowCountHud() {
   }

   public static boolean render(MinecraftClient mc, HudRenderEvent event) {
      if (mc.player == null || mc.options.hudHidden) {
         return false;
      }

      ClickHelper helper;
      try {
         helper = ClickHelper.getInstance();
      } catch (Throwable ignored) {
         return false;
      }
      if (helper == null || !helper.isEnabled() || !helper.showArrows.isValue()) {
         return false;
      }

      int total = 0;
      for (int i = 0; i < mc.player.getInventory().size(); i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (stack.isIn(ItemTags.ARROWS)) {
            total += stack.getCount();
         }
      }

      String text = String.valueOf(total);
      float scale = GuiScale.windowScale() / GuiScale.baseScale();
      float size = 6.0F * scale;
      float outline = 0.7F * scale;
      boolean drawn = false;

      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (!stack.isOf(Items.BOW) && !stack.isOf(Items.CROSSBOW)) {
            continue;
         }

         float x = (event.getCount() / 2.0F - 96.0F + slot * 20.0F + 16.0F) * scale - FontText.textWidth(FontFace.BOLD, text, size);
         float y = (event.getCount2() - 19.0F + 6.0F) * scale - size;
         FontText.drawText(FontFace.BOLD, text, x - outline, y, size, 0xFF000000);
         FontText.drawText(FontFace.BOLD, text, x + outline, y, size, 0xFF000000);
         FontText.drawText(FontFace.BOLD, text, x, y - outline, size, 0xFF000000);
         FontText.drawText(FontFace.BOLD, text, x, y + outline, size, 0xFF000000);
         FontText.drawText(FontFace.BOLD, text, x, y, size, -1);
         drawn = true;
      }

      return drawn;
   }
}
