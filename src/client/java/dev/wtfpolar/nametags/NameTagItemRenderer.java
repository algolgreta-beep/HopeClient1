package dev.wtfpolar.nametags;

import java.awt.Color;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.item.ItemStack;
import dev.wtfpolar.utils.render.Draw;
import dev.wtfpolar.utils.render.ItemRender;
import dev.wtfpolar.utils.render.font.Font;
import dev.wtfpolar.utils.render.font.Fonts;

public final class NameTagItemRenderer {
   private static final float COUNT_SIZE = 11.0F;
   private static final float COUNT_LIFT = 11.0F;
   private static final float BAR_LIFT = 1.5F;
   private static final float BAR_HEIGHT = 3.0F;
   private static final float MIN_ITEM_ALPHA = 0.5F;

   private NameTagItemRenderer() {
   }

   public static void draw(DrawContext context, ItemStack stack, float x, float y, float size, float alpha) {
      if (stack != null && !stack.isEmpty() && !(size <= 0.0F) && !(alpha <= 0.001F)) {
         float gs = MinecraftClient.getInstance().getWindow().getScaleFactor();
         float scale = size / 16.0F;
         if (alpha >= 0.5F) {
            if (ItemRender.needsContextRender(stack)) {
               ItemRender.drawItemWithContext(context, stack, x, y, scale, alpha);
            } else {
               ItemRender.drawItem(stack, x, y, scale, alpha);
            }
         }

         if (stack.getCount() > 1) {
            Font font = Fonts.sf_medium;
            String count = String.valueOf(stack.getCount());
            float width = font.getWidth(count, 11.0F);
            font.draw(count, x + size / 2.0F - width / 2.0F, y - 11.0F, 11.0F, withAlpha(Color.WHITE, alpha).getRGB());
         }

         if (stack.isDamageable() && stack.isDamaged()) {
            float fraction = (float)(stack.getMaxDamage() - stack.getDamage()) / stack.getMaxDamage();
            float filled = Math.round(size * fraction);
            int a = Math.max(0, Math.min(255, Math.round(255.0F * alpha)));
            int r = Math.max(0, Math.min(255, (int)(255.0F * (1.0F - fraction))));
            int g = Math.max(0, Math.min(255, (int)(255.0F * fraction)));
            Draw.rect(x, y + size - 1.5F, size, 3.0F, withAlpha(Color.BLACK, alpha).getRGB(), 0.0F);
            Draw.rect(x, y + size - 1.5F, filled, 3.0F, a << 24 | r << 16 | g << 8, 0.0F);
         }
      }
   }

   private static Color withAlpha(Color color, float alpha) {
      int a = Math.max(0, Math.min(255, Math.round(color.getAlpha() * Math.max(0.0F, Math.min(1.0F, alpha)))));
      return new Color(color.getRed(), color.getGreen(), color.getBlue(), a);
   }
}
