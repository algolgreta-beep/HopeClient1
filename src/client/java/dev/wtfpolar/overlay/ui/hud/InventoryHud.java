package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ItemRenderCache;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.util.ItemDrawOptions;

import net.minecraft.client.MinecraftClient;
import net.minecraft.item.ItemStack;

public final class InventoryHud {
   private static final Animation animation = new Animation();

   public static void renderInventory(MinecraftClient minecraftClient, float value, float value2) {
      if (minecraftClient.player != null) {
         boolean flag = false;

         for (int index = 9; index < 36 && !flag; index++) {
            flag = !minecraftClient.player.getInventory().getStack(index).isEmpty();
         }

         animation.update();
         animation.animateTo(!flag && !HudRenderContext.isVisible() ? 0.0 : 1.0, 0.4, Easings.EASE_OUT_QUART);
         float value3 = animation.floatValue();
         if (!(value3 <= 0.001F)) {
            float value4 = Math.max(16.0F + FontText.textWidth(FontFace.SEMI_BOLD, "Inventory", 6.0F) + 4.0F, 111.0F);
            float value5 = 51.0F;
            float[] floatArray = HudManager.getPosition("inventory", value, value2);
            HudManager.register("inventory", floatArray[0], floatArray[1], value4, value5);
            HudRenderContext.pushTranslate(floatArray[0] + value4 / 2.0F, floatArray[1] + value5 / 2.0F, value3);
            HudStyle.drawHeader(floatArray[0], floatArray[1], value4, value3, HudIcons.INVENTORY, "Inventory");
            float value6 = floatArray[0] + (value4 - 111.0F) / 2.0F;
            float value7 = floatArray[1] + 13.0F + 2.0F;

            for (int index2 = 0; index2 < 3; index2++) {
               float value8 = value7 + index2 * 12.5F;
               for (int index3 = 0; index3 < 9; index3++) {
                  HudStyle.drawPanelBlur(value6 + index3 * 12.5F, value8, 11.0F, 11.0F, value3, 3.0F,
                     dev.wtfpolar.overlay.render.ShapeDrawing.ShapeDrawingEntry.LOW);
               }

               for (int index4 = 0; index4 < 9; index4++) {
                  ItemStack stack = minecraftClient.player.getInventory().getStack(9 + index2 * 9 + index4);
                  if (!stack.isEmpty()) {
                     float value10 = Math.round((value6 + index4 * 12.5F + 1.5F) * 2.0F) / 2.0F;
                     float value11 = Math.round((value8 + 1.5F) * 2.0F) / 2.0F;
                     ItemRenderCache.drawItem(stack, value10, value11, 8.0F, ItemDrawOptions.decorated(value3));
                  }
               }
            }

            HudRenderContext.popMatrix2();
         }
      }
   }
}
