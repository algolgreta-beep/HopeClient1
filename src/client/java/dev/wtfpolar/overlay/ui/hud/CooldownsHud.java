package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.util.ItemCooldownAccess;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.module.render.InterfaceModule;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import dev.wtfpolar.overlay.render.Render2D;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Map.Entry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.text.TextColor;
import net.minecraft.util.Formatting;

public final class CooldownsHud {
   private static final Item[] items = new Item[]{
      Items.ENDER_EYE,
      Items.ENDER_PEARL,
      Items.SUGAR,
      Items.MACE,
      Items.ENCHANTED_GOLDEN_APPLE,
      Items.TRIDENT,
      Items.CROSSBOW,
      Items.DRIED_KELP,
      Items.NETHERITE_SCRAP
   };
   private static final CooldownsHud.CooldownsEntry cooldownsEntry = new CooldownsHud.CooldownsEntry(Items.ENDER_EYE);
   private static long time;
   private static int count;
   private static final Map<Item, CooldownsHud.CooldownsEntry> cooldownsEntryByKey = new LinkedHashMap<>();
   private static final Map<Item, CooldownsHud.CooldownsEntry2> cooldownsEntry2ByKey = new LinkedHashMap<>();
   private static final List<CooldownsHud.CooldownsEntry> cooldownsEntrys = new ArrayList<>();
   private static final Animation animation = new Animation();
   private static final Animation animation2 = new Animation();
   private static final Animation animation3 = new Animation();
   private static final Animation animation4 = new Animation();
   private static float floatValue2;
   private static float max2;

   static float remainingCooldown(Item item) {
      CooldownsHud.CooldownsEntry2 cooldownsEntry2 = cooldownsEntry2ByKey.get(item);
      return cooldownsEntry2 == null ? 0.0F : Math.max(0.0F, cooldownsEntry2.value4 - (float)(System.currentTimeMillis() - cooldownsEntry2.currentTimeMillis2) / 1000.0F);
   }

   private static TextColor nameColor(ItemStack itemStack) {
      TextColor[] textColorArray = new TextColor[]{null};
      itemStack.getName().visit((style, value5) -> {
         if (textColorArray[0] == null && style.getColor() != null && !value5.isBlank()) {
            textColorArray[0] = style.getColor();
         }

         return Optional.empty();
      }, Style.EMPTY);
      return textColorArray[0] != null ? textColorArray[0] : TextColor.fromFormatting(itemStack.getRarity().getFormatting());
   }

   private static void updateTimerText(CooldownsHud.CooldownsEntry cooldownsEntry2, int count4) {
      if (count4 != cooldownsEntry2.count2) {
         cooldownsEntry2.count2 = count4;
         int count5 = (count4 + 9) / 10;
         int count6 = count5 / 60;
         int count7 = count5 % 60;
         cooldownsEntry2.text2 = count6 > 0 ? count6 + "м " + count7 + "с" : count7 + "с";
         cooldownsEntry2.value2 = FontText.textWidth(FontFace.SEMI_BOLD, cooldownsEntry2.text2, 6.0F);
      }
   }

   private static ItemStack findStack(MinecraftClient minecraftClient, Item item, CooldownsHud.CooldownsEntry2 cooldownsEntry2) {
      int changeCount = minecraftClient.player.getInventory().getChangeCount();
      long currentTimeMillis3 = System.currentTimeMillis();
      if (cooldownsEntry2.itemStack4 == null
         || cooldownsEntry2.object != minecraftClient.player
         || cooldownsEntry2.count3 != changeCount
         || currentTimeMillis3 - cooldownsEntry2.time2 >= 1000L) {
         cooldownsEntry2.itemStack4 = findStackByName(minecraftClient, item, cooldownsEntry2.text3);
         cooldownsEntry2.object = minecraftClient.player;
         cooldownsEntry2.count3 = changeCount;
         cooldownsEntry2.time2 = currentTimeMillis3;
      }

      return cooldownsEntry2.itemStack4;
   }

   private CooldownsHud() {
   }

   public static void startCooldown(String text4, Item item, float value5) {
      CooldownsHud.CooldownsEntry2 cooldownsEntry2 = cooldownsEntry2ByKey.get(item);
      if (cooldownsEntry2 == null || !((float)(System.currentTimeMillis() - cooldownsEntry2.currentTimeMillis2) < cooldownsEntry2.value4 * 1000.0F)) {
         CooldownsHud.CooldownsEntry2 cooldownsEntry22 = new CooldownsHud.CooldownsEntry2();
         cooldownsEntry22.text3 = text4;
         cooldownsEntry22.currentTimeMillis2 = System.currentTimeMillis();
         cooldownsEntry22.value4 = value5;
         cooldownsEntry2ByKey.put(item, cooldownsEntry22);
      }
   }

   private static void collectCooldowns(MinecraftClient minecraftClient) {
      cooldownsEntrys.clear();
      cooldownsEntryByKey.values().forEach(value5 -> value5.visible = false);
      if (minecraftClient.player != null) {
         for (int index = 0; index < minecraftClient.player.getInventory().size(); index++) {
            trackItem(minecraftClient, minecraftClient.player.getInventory().getStack(index));
         }

         trackItem(minecraftClient, minecraftClient.player.getOffHandStack());
         cooldownsEntry2ByKey.values().removeIf(it -> (float)(System.currentTimeMillis() - it.currentTimeMillis2) >= it.value4 * 1000.0F);

         for (Entry<Item, CooldownsHud.CooldownsEntry2> cooldownsEntry2 : cooldownsEntry2ByKey.entrySet()) {
            CooldownsHud.CooldownsEntry2 value = cooldownsEntry2.getValue();
            float value6 = Math.max(0.0F, value.value4 - (float)(System.currentTimeMillis() - value.currentTimeMillis2) / 1000.0F);
            CooldownsHud.CooldownsEntry ifAbsent = cooldownsEntryByKey.computeIfAbsent(cooldownsEntry2.getKey(), CooldownsHud.CooldownsEntry::new);
            ifAbsent.itemStack3 = findStack(minecraftClient, cooldownsEntry2.getKey(), value);
            ifAbsent.name = value.text3;
            ifAbsent.flag = true;
            updateTimerText(ifAbsent, Math.round(value6 * 10.0F));
            ifAbsent.visible = true;
         }
      }

      for (CooldownsHud.CooldownsEntry cooldownsEntry2 : cooldownsEntryByKey.values()) {
         if (cooldownsEntry2.visible || cooldownsEntry2.visibilityAnimation.floatValue() > 0.001) {
            cooldownsEntrys.add(cooldownsEntry2);
         }
      }

      cooldownsEntryByKey.entrySet()
         .removeIf(
            it -> !it.getValue().visible
               && it.getValue().visibilityAnimation.floatValue() <= 0.001
               && it.getValue().visibilityAnimation.isFinished()
         );
      cooldownsEntry.visible = cooldownsEntrys.isEmpty() && HudRenderContext.isVisible();
      if (cooldownsEntry.visible) {
         long currentTimeMillis3 = System.currentTimeMillis();
         float value5 = (float)(10000L - (currentTimeMillis3 - time)) / 1000.0F;
         if (value5 <= 0.0F) {
            time = currentTimeMillis3;
            count++;
            value5 = 10.0F;
         }

         Item item = items[count % items.length];
         if (cooldownsEntry.itemStack3 == null || !cooldownsEntry.itemStack3.isOf(item)) {
            cooldownsEntry.itemStack3 = new ItemStack(item);
         }

         cooldownsEntry.name = "Example Cooldown";
         cooldownsEntry.flag = true;
         updateTimerText(cooldownsEntry, Math.round(Math.max(1.0F, value5) * 10.0F));
      } else {
         time = 0L;
      }

      if (cooldownsEntry.visible || cooldownsEntry.visibilityAnimation.floatValue() > 0.001) {
         cooldownsEntrys.add(cooldownsEntry);
      }

      for (CooldownsHud.CooldownsEntry cooldownsEntry2 : cooldownsEntrys) {
         cooldownsEntry2.value3 = entryWidth(cooldownsEntry2);
      }

      cooldownsEntrys.sort(Comparator.<CooldownsHud.CooldownsEntry>comparingDouble(value7 -> value7.value3).reversed());

      for (CooldownsHud.CooldownsEntry cooldownsEntry2 : cooldownsEntrys) {
         cooldownsEntry2.visibilityAnimation.update();
         cooldownsEntry2.visibilityAnimation.animateTo(cooldownsEntry2.visible ? 1.0 : 0.0, 0.6, Easings.EASE_OUT_QUART);
      }
   }

   static {
      animation2.resetTo(1.0);
   }

   private static ItemStack findStackByName(MinecraftClient minecraftClient, Item item, String text4) {
      ItemStack itemStack = ItemStack.EMPTY;
      String[] stringArray = text4.toLowerCase(Locale.ROOT).split("/");

      for (int index = 0; index < minecraftClient.player.getInventory().size() + 1; index++) {
         ItemStack itemStack2 = index < minecraftClient.player.getInventory().size()
            ? minecraftClient.player.getInventory().getStack(index)
            : minecraftClient.player.getOffHandStack();
         if (!itemStack2.isEmpty() && itemStack2.isOf(item)) {
            if (itemStack.isEmpty()) {
               itemStack = itemStack2;
            }

            String strip2 = Formatting.strip(itemStack2.getName().getString());
            if (strip2 != null) {
               strip2 = strip2.toLowerCase(Locale.ROOT);

               for (String text5 : stringArray) {
                  if (!text5.isBlank() && strip2.contains(text5.trim())) {
                     return itemStack2.copy();
                  }
               }
            }
         }
      }

      return itemStack.isEmpty() ? new ItemStack(item) : itemStack.copy();
   }

   private static float entryWidth(CooldownsHud.CooldownsEntry cooldownsEntry2) {
      float[] floatArray = new float[]{0.0F};
      displayName(cooldownsEntry2).visit((style, value5) -> {
         floatArray[0] += FontText.textWidth(FontFace.SEMI_BOLD, value5, 6.0F);
         return Optional.empty();
      }, Style.EMPTY);
      return floatArray[0];
   }

   public static float renderList(MinecraftClient minecraftClient, float value5, float value6) {
      collectCooldowns(minecraftClient);
      float value7 = HudStyle.titleWidth("Cooldowns");
      float value8 = 0.0F;
      float value9 = 0.0F;
      float value10 = 13.0F;

      for (CooldownsHud.CooldownsEntry cooldownsEntry2 : cooldownsEntrys) {
         value8 = Math.max(value8, HudStyle.contentWidth(8.0F, cooldownsEntry2.value2));
         value9 = Math.max(value9, HudStyle.paddedWidth(cooldownsEntry2.value3));
         value10 += 14.0F * cooldownsEntry2.visibilityAnimation.floatValue();
      }

      float value11 = value8 + (value8 > 0.0F && value9 > 0.0F ? 2.0F : 0.0F) + value9;
      float cooldownsEntry2 = Math.max(value7, Math.max(value11, 1.0F));
      boolean empty2 = !cooldownsEntrys.isEmpty() || HudRenderContext.isVisible();
      animation.update();
      animation.animateTo(empty2 ? 1.0 : 0.0, 0.4, Easings.EASE_OUT_QUART);
      animation2.update();
      if (!cooldownsEntrys.isEmpty()) {
         animation2.animateTo(Math.max(cooldownsEntry2, 1.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      animation3.update();
      if (!cooldownsEntrys.isEmpty()) {
         animation3.animateTo(Math.max(cooldownsEntry2, 1.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      animation4.update();
      if (!cooldownsEntrys.isEmpty()) {
         animation4.animateTo(Math.max(value8, 0.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      floatValue2 = animation2.floatValue();
      max2 = Math.max(value10, 1.0F);
      float value12 = animation.floatValue();
      if (value12 <= 0.001F) {
         return 0.0F;
      }

      float[] floatArray = HudManager.getPosition("cooldowns", value5 - floatValue2, value6);
      float value13 = floatArray[0];
      float value14 = floatArray[1];
      HudManager.register("cooldowns", value13, value14, floatValue2, max2);
      HudRenderContext.pushTranslate(value13 + floatValue2 / 2.0F, value14 + max2 / 2.0F, value12);
      HudStyle.drawHeader(
         value13, value14, Math.max(animation3.floatValue(), 1.0F), value12, HudIcons.COOLDOWNS, "Cooldowns"
      );
      float value15 = value14 + 15.0F;

      for (CooldownsHud.CooldownsEntry cooldownsEntry3 : cooldownsEntrys) {
         renderEntry(value13, value15, value12, cooldownsEntry3);
         value15 += 13.0F * cooldownsEntry3.visibilityAnimation.floatValue();
      }

      HudRenderContext.popMatrix2();
      return max2 * value12 + 8.0F * value12;
   }

   private static void trackItem(MinecraftClient minecraftClient, ItemStack itemStack) {
      if (!itemStack.isEmpty() && !itemStack.isOf(Items.BOW) && !itemStack.isOf(Items.CROSSBOW) && !itemStack.isOf(Items.TRIDENT)) {
         if (!(minecraftClient.player.getItemCooldownManager().getCooldownProgress(itemStack, 0.0F) <= 0.001F)) {
            CooldownsHud.CooldownsEntry ifAbsent = cooldownsEntryByKey.computeIfAbsent(itemStack.getItem(), CooldownsHud.CooldownsEntry::new);
            if (!ifAbsent.visible) {
               int itemCooldownManager = ((ItemCooldownAccess)minecraftClient.player.getItemCooldownManager()).remainingCooldownTicks(itemStack);
               updateTimerText(ifAbsent, Math.max(0, Math.round(itemCooldownManager / 2.0F)));
               if (ifAbsent.itemStack3 == null || ifAbsent.itemStack3.getItem() != itemStack.getItem()) {
                  ifAbsent.itemStack3 = itemStack.copy();
                  ifAbsent.name = itemStack.getName().getString();
               }

               ifAbsent.flag = false;
               ifAbsent.visible = true;
            }
         }
      }
   }

   public static void renderHotbarOverlay(MinecraftClient minecraftClient, float value5, float value6) {
      if (minecraftClient.player != null) {
         float value7 = GuiScale.windowScale() / GuiScale.baseScale();

         for (int index = 0; index < 9; index++) {
            ItemStack stack = minecraftClient.player.getInventory().getStack(index);
            if (!stack.isEmpty() && !stack.isOf(Items.BOW) && !stack.isOf(Items.CROSSBOW) && !stack.isOf(Items.TRIDENT)) {
               float value8 = Math.max(
                  ((ItemCooldownAccess)minecraftClient.player.getItemCooldownManager()).remainingCooldownTicks(stack) / 20.0F,
                  remainingCooldown(stack.getItem())
               );
               if (!(value8 <= 0.05F)) {
                  float value9 = value5 / 2.0F - 91.0F + 3.0F + index * 20.0F;
                  Render2D.drawRect2(
                     value9 * value7,
                     (value6 - 19.0F) * value7,
                     16.0F * value7,
                     16.0F * value7,
                     2.0F * value7,
                     Math.round(InterfaceModule.getInstance2().cooldownSlotDim.floatValue() * 2.55F) << 24
                  );
                  String text4 = String.valueOf((int)Math.ceil(value8));
                  float value10 = 5.0F * value7;
                  float value11 = 0.7F * value7;
                  float value12 = (value9 + 1.0F) * value7;
                  float value13 = (value6 - 19.0F + 2.5F) * value7 - value10 / 2.0F;
                  int count4 = value8 > 30.0F ? -50384 : (value8 <= 5.0F ? -12517568 : (value8 < 15.0F ? -20440 : -34264));
                  FontText.drawText(FontFace.BOLD, text4, value12 - value11, value13, value10, -16777216);
                  FontText.drawText(FontFace.BOLD, text4, value12 + value11, value13, value10, -16777216);
                  FontText.drawText(FontFace.BOLD, text4, value12, value13 - value11, value10, -16777216);
                  FontText.drawText(FontFace.BOLD, text4, value12, value13 + value11, value10, -16777216);
                  FontText.drawText(FontFace.BOLD, text4, value12, value13, value10, count4);
               }
            }
         }
      }
   }

   private static Text displayName(CooldownsHud.CooldownsEntry cooldownsEntry2) {
      if (cooldownsEntry2.itemStack3 == null || cooldownsEntry2.itemStack3.isEmpty()) {
         return Text.literal(cooldownsEntry2.name);
      } else {
         return cooldownsEntry2.flag
            ? Text.literal(cooldownsEntry2.name).styled(style -> style.withColor(nameColor(cooldownsEntry2.itemStack3)))
            : cooldownsEntry2.itemStack3
               .getName()
               .copy()
               .styled(style2 -> style2.getColor() == null ? style2.withColor(cooldownsEntry2.itemStack3.getRarity().getFormatting()) : style2);
      }
   }

   private static void renderEntry(float value5, float value6, float value7, CooldownsHud.CooldownsEntry cooldownsEntry2) {
      float alpha = cooldownsEntry2.visibilityAnimation.floatValue() * value7;
      if (alpha <= 0.001F) {
         return;
      }
      float x = value5 - HudStyle.slideOffset(alpha);
      float w = Math.max(animation3.floatValue(), 1.0F);
      float textY = HudStyle.rowHeight(value6);
      HudStyle.drawRow(x, value6, w, alpha, dev.wtfpolar.overlay.render.ThemeColors.count4);
      if (cooldownsEntry2.itemStack3 != null && !cooldownsEntry2.itemStack3.isEmpty()) {
         ItemRenderCache.drawItem(cooldownsEntry2.itemStack3, Math.round((x + 5.5F) * 2.0F) / 2.0F,
                 Math.round((value6 + 1.5F) * 2.0F) / 2.0F, 8.0F, ItemDrawOptions.noDecorations(alpha));
      }
      int base = UiTheme.withAlpha(HudStyle.textColor(1.0F), alpha);
      float[] cursor = new float[]{x + 16.0F};
      displayName(cooldownsEntry2).visit((style, part) -> {
         if (!part.isEmpty()) {
            int color = style.getColor() != null ? style.getColor().getRgb() & 16777215 | base & 0xFF000000 : base;
            FontText.drawText(FontFace.SEMI_BOLD, part, cursor[0], textY, 6.0F, color);
            cursor[0] += FontText.textWidth(FontFace.SEMI_BOLD, part, 6.0F);
         }
         return Optional.empty();
      }, Style.EMPTY);
      if (cooldownsEntry2.text2 != null && !cooldownsEntry2.text2.isEmpty()) {
         HudStyle.drawBadge(x + w - 2.0F, value6, cooldownsEntry2.text2, alpha);
      }
   }

   private static final class CooldownsEntry extends DraggableHudElement {
      String name = "";
      String text2 = "";
      float value2;
      float value3;
      int count2 = -1;
      boolean flag;
      ItemStack itemStack3;

      CooldownsEntry(Item item) {
      }
   }

   private static final class CooldownsEntry2 {
      String text3 = "";
      long currentTimeMillis2;
      float value4;
      ItemStack itemStack4;
      Object object;
      int count3;
      long time2;
   }
}
