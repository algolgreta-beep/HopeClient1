package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ItemRenderCache;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import dev.wtfpolar.overlay.module.player.UseTrackerModule;

import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class ArrowsHud {
   private static final Animation animation = new Animation();
   private static ItemStack itemStack = Items.ARROW.getDefaultStack();
   private static int count;

   private ArrowsHud() {
   }

   public static void renderArrows(float value, float value2) {
      UseTrackerModule useTrackerModule = UseTrackerModule.getInstance();
      boolean flag = useTrackerModule.useTicks() > 0;
      if (flag) {
         itemStack = useTrackerModule.activeStack();
         count = useTrackerModule.useTicks();
      } else if (HudRenderContext.isVisible()) {
         itemStack = Items.ARROW.getDefaultStack();
         count = 3;
      }

      animation.update();
      animation.animateTo(!flag && !HudRenderContext.isVisible() ? 0.0 : 1.0, 0.4, Easings.EASE_OUT_QUART);
      float value3 = animation.floatValue();
      String text = String.valueOf(count);
      float value4 = 13.0F + FontText.textWidth(FontFace.SEMI_BOLD, text, 7.0F);
      float value5 = 10.0F;
      float[] floatArray = HudManager.getPosition("arrows", value / 2.0F - value4 / 2.0F, value2 / 2.0F + 18.0F);
      HudManager.register("arrows", floatArray[0], floatArray[1], value4, value5);
      if (!(value3 <= 0.001F)) {
         HudRenderContext.pushTranslate(floatArray[0] + value4 / 2.0F, floatArray[1] + value5 / 2.0F, value3);
         ItemRenderCache.drawItem(
            itemStack,
            Math.round(floatArray[0] * 2.0F) / 2.0F,
            Math.round(floatArray[1] * 2.0F) / 2.0F,
            10.0F,
            ItemDrawOptions.noDecorations(value3)
         );
         FontText.drawText(
            FontFace.SEMI_BOLD, text, floatArray[0] + 13.0F, floatArray[1] + 1.5F, 7.0F, HudStyle.textColor(value3)
         );
         HudRenderContext.popMatrix2();
      }
   }
}
