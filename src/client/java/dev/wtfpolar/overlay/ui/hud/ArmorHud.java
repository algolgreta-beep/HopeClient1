package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.ui.UiTheme;
import dev.wtfpolar.overlay.util.Animation;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

public final class ArmorHud {
   private static final EquipmentSlot[] SLOTS = {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS,
      EquipmentSlot.FEET, EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND};
   private static final ItemStack[] EXAMPLE = {new ItemStack(Items.NETHERITE_HELMET), new ItemStack(Items.NETHERITE_CHESTPLATE),
      new ItemStack(Items.NETHERITE_LEGGINGS), new ItemStack(Items.NETHERITE_BOOTS), new ItemStack(Items.NETHERITE_SWORD), new ItemStack(Items.TOTEM_OF_UNDYING)};
   private static final Animation visibility = new Animation();
   private static final Animation width = new Animation();
   private static final float ROW = 11.0F, PAD = 5.0F, SIZE = 6.0F;

   private ArmorHud() {}

   private static Text name(ItemStack stack) {
      return stack.getName().copy().styled(s -> s.getColor() == null ? s.withColor(stack.getRarity().getFormatting()) : s);
   }

   private static float nameWidth(Text text) {
      float[] w = {0};
      text.visit((style, part) -> { w[0] += FontText.textWidth(FontFace.SEMI_BOLD, part, SIZE); return Optional.empty(); }, Style.EMPTY);
      return w[0];
   }

   public static void render(MinecraftClient mc, float defX, float defY) {
      List<ItemStack> stacks = new ArrayList<>();
      for (EquipmentSlot slot : SLOTS) {
         ItemStack stack = mc.player.getEquippedStack(slot);
         if (!stack.isEmpty()) stacks.add(stack);
      }
      if (stacks.isEmpty() && HudRenderContext.isVisible()) stacks.addAll(List.of(EXAMPLE));
      visibility.update();
      visibility.animateTo(stacks.isEmpty() ? 0.0 : 1.0, 0.4, Easings.EASE_OUT_QUART);
      float alpha = visibility.floatValue();
      if (alpha <= 0.001F || stacks.isEmpty()) return;

      float nameW = 0, numW = 0;
      List<Text> names = new ArrayList<>();
      List<String> nums = new ArrayList<>();
      for (ItemStack stack : stacks) {
         Text n = name(stack);
         names.add(n);
         nameW = Math.max(nameW, nameWidth(n));
         String num = stack.isDamageable() ? String.valueOf(stack.getMaxDamage() - stack.getDamage()) : "";
         nums.add(num);
         numW = Math.max(numW, FontText.textWidth(FontFace.SEMI_BOLD, num, SIZE));
      }
      float target = Math.max(HudStyle.titleWidth("Armor"), PAD + nameW + 10.0F + 8.0F + 5.0F + numW + PAD);
      width.update();
      width.animateTo(target, 0.6, Easings.EASE_OUT_QUART);
      float w = Math.max(width.floatValue(), 1.0F);
      float h = 15.0F + stacks.size() * 13.0F;

      float[] pos = HudManager.getPosition("armor", defX, defY);
      float x = pos[0], y = pos[1];
      HudManager.register("armor", x, y, w, h);
      HudRenderContext.pushTranslate(x + w / 2.0F, y + h / 2.0F, alpha);
      HudStyle.drawHeader(x, y, w, alpha, HudIcons.ARMOR, "Armor");

      int text = UiTheme.withAlpha(HudStyle.textColor(1.0F), alpha);
      int gray = UiTheme.withAlpha(0xFFB4B7BF, alpha);
      float rowY = y + 15.0F;
      for (int i = 0; i < stacks.size(); i++) {
         float ty = HudStyle.rowHeight(rowY);
         ItemStack rowStack = stacks.get(i);
         float durability = rowStack.isDamageable() && rowStack.getMaxDamage() > 0
            ? 1.0F - rowStack.getDamage() / (float) rowStack.getMaxDamage() : 1.0F;
         int durColor = durability < 0.5F
            ? UiTheme.lerpColor(0xFFFF4D4D, 0xFFFFC94D, durability * 2.0F)
            : UiTheme.lerpColor(0xFFFFC94D, 0xFF5BE38A, (durability - 0.5F) * 2.0F);
         HudStyle.drawRow(x, rowY, w, alpha, durColor);
         ItemRenderCache.drawItem(rowStack, Math.round((x + 5.5F) * 2.0F) / 2.0F, Math.round((rowY + 1.5F) * 2.0F) / 2.0F, 8.0F, ItemDrawOptions.noDecorations(alpha));
         float[] tx = {x + 16.0F};
         names.get(i).visit((style, part) -> {
            if (!part.isEmpty()) {
               int color = style.getColor() != null ? style.getColor().getRgb() & 0xFFFFFF | text & 0xFF000000 : text;
               FontText.drawText(FontFace.SEMI_BOLD, part, tx[0], ty, SIZE, color);
               tx[0] += FontText.textWidth(FontFace.SEMI_BOLD, part, SIZE);
            }
            return Optional.empty();
         }, Style.EMPTY);
         if (!nums.get(i).isEmpty()) {
            HudStyle.drawBadge(x + w - 2.0F, rowY, nums.get(i), alpha);
         }
         rowY += 13.0F;
      }
      HudRenderContext.popMatrix2();
   }
}
