package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.util.ItemCooldownAccess;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.util.Colors;
import dev.wtfpolar.mixin.overlay.ContainerComponentMixin;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import dev.wtfpolar.overlay.module.player.ServerHelperModule;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.block.Block;
import net.minecraft.block.ShulkerBoxBlock;
import net.minecraft.client.MinecraftClient;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

public final class ServerKeybindsHud {
   private static final Map<String, ServerKeybindsHud.ServerKeybindsEntry> serverKeybindsEntryByKey = new HashMap<>();
   private static final List<ServerKeybindsHud.ServerKeybindsEntry> serverKeybindsEntrys = new ArrayList<>();
   private static final Animation animation = new Animation();
   private static float max2;
   private static float max3;

   private static float keyWidth(ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry) {
      float value = serverKeybindsEntry.animation.floatValue();
      float value2 = FontText.textWidth(FontFace.SEMI, serverKeybindsEntry.text, 6.0F);
      float empty = serverKeybindsEntry.text2.isEmpty() ? 0.0F : FontText.textWidth(FontFace.SEMI, serverKeybindsEntry.text2, 6.0F);
      return value2 * (1.0F - value) + empty * value;
   }

   private static void refreshStacks(MinecraftClient minecraftClient, ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry, ServerHelperModule.ServerHelperEntry serverHelperEntry) {
      int count2 = 0;
      ItemStack itemStack = ItemStack.EMPTY;

      for (int index = 0; index < minecraftClient.player.getInventory().size(); index++) {
         ItemStack stack = minecraftClient.player.getInventory().getStack(index);
         if (serverHelperEntry.matches(stack)) {
            count2 += stack.getCount();
            if (itemStack.isEmpty()) {
               itemStack = stack;
            }
         }

         if (stack.get(DataComponentTypes.BUNDLE_CONTENTS) != null) {
            for (ItemStack itemStack2 : stack.get(DataComponentTypes.BUNDLE_CONTENTS).iterate()) {
               if (serverHelperEntry.matches(itemStack2)) {
                  count2 += itemStack2.getCount();
                  if (itemStack.isEmpty()) {
                     itemStack = itemStack2;
                  }
               }
            }
         }

         if (Block.getBlockFromItem(stack.getItem()) instanceof ShulkerBoxBlock && stack.get(DataComponentTypes.CONTAINER) != null) {
            for (ItemStack itemStack3 : ((ContainerComponentMixin)(Object)stack.get(DataComponentTypes.CONTAINER)).getItems()) {
               if (serverHelperEntry.matches(itemStack3)) {
                  count2 += itemStack3.getCount();
                  if (itemStack.isEmpty()) {
                     itemStack = itemStack3;
                  }
               }

               if (itemStack3.get(DataComponentTypes.BUNDLE_CONTENTS) != null) {
                  for (ItemStack itemStack4 : itemStack3.get(DataComponentTypes.BUNDLE_CONTENTS).iterate()) {
                     if (serverHelperEntry.matches(itemStack4)) {
                        count2 += itemStack4.getCount();
                        if (itemStack.isEmpty()) {
                           itemStack = itemStack4;
                        }
                     }
                  }
               }
            }
         }
      }

      if (!itemStack.isEmpty()) {
         serverKeybindsEntry.itemStack6 = itemStack.copy();
      }

      serverKeybindsEntry.count = count2;
      serverKeybindsEntry.flag = false;
      ItemStack itemStack5 = !itemStack.isEmpty()
         ? itemStack
         : (serverHelperEntry.getItem() != null ? new ItemStack(serverHelperEntry.getItem()) : ItemStack.EMPTY);
      if (!itemStack5.isEmpty() && minecraftClient.player.getItemCooldownManager().getCooldownProgress(itemStack5, 0.0F) > 0.001F) {
         int itemCooldownManager2 = ((ItemCooldownAccess)minecraftClient.player.getItemCooldownManager()).remainingCooldownTicks(itemStack5);
         serverKeybindsEntry.itemCooldownManager = minecraftClient.player.getItemCooldownManager().getCooldownProgress(itemStack5, 0.0F);
         int count3 = Math.max(0, Math.round(itemCooldownManager2 / 2.0F));
         serverKeybindsEntry.text2 = count3 / 10 + "." + count3 % 10 + "с";
         serverKeybindsEntry.flag = true;
         if (itemStack.isEmpty()) {
            serverKeybindsEntry.itemStack6 = itemStack5.copy();
         }
      }

      serverKeybindsEntry.visible = count2 > 0 || serverKeybindsEntry.flag;
   }

   private ServerKeybindsHud() {
   }

   private static float entryWidth(ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry) {
      return HudStyle.contentWidth(8.0F + (serverKeybindsEntry.itemStacks == null ? 0.0F : (serverKeybindsEntry.itemStacks.size() - 1) * 9.5F), keyWidth(serverKeybindsEntry));
   }

   public static float renderList(MinecraftClient minecraftClient, float value, float value2) {
      collect(minecraftClient);
      float value3 = 0.0F;
      float value4 = 0.0F;
      int count2 = 1;
      boolean flag2 = false;

      for (ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry : serverKeybindsEntrys) {
         float value6 = entryWidth(serverKeybindsEntry);
         if (value4 > 0.0F && value4 + value6 > 150.0F) {
            count2++;
            value4 = 0.0F;
         }

         serverKeybindsEntry.sortIndex = count2 - 1;
         serverKeybindsEntry.yOffset = value4;
         value4 += value6 + 2.0F;
         value3 = Math.max(value3, value4 - 2.0F);
         flag2 = true;
      }

      float value5 = flag2 ? 2.0F + count2 * 11.0F + (count2 - 1) * 2.0F : 0.0F;
      animation.update();
      animation.animateTo(serverKeybindsEntrys.isEmpty() ? 0.0 : 1.0, 0.4, Easings.EASE_OUT_QUART);
      if (flag2) {
         max2 = Math.max(value3, 1.0F);
         max3 = Math.max(value5, 1.0F);
      }

      float serverKeybindsEntry = animation.floatValue();
      if (serverKeybindsEntry <= 0.001F) {
         return 0.0F;
      }

      float[] floatArray = HudManager.getPosition("serverbinds", value, value2);
      float value7 = floatArray[0] - max2 / 2.0F;
      float value8 = floatArray[1] - max3;
      HudManager.registerElement("serverbinds", value7, value8, max2, max3, floatArray[0], floatArray[1]);
      HudRenderContext.pushTranslate(value7 + max2 / 2.0F, value8 + max3 / 2.0F, serverKeybindsEntry);

      for (ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry2 : serverKeybindsEntrys) {
         float value9 = serverKeybindsEntry2.visibilityAnimation.floatValue() * serverKeybindsEntry;
         if (!(value9 <= 0.001F)) {
            renderEntry(value7 + serverKeybindsEntry2.yOffset, value8 + serverKeybindsEntry2.sortIndex * 13.0F, value9, serverKeybindsEntry2);
         }
      }

      HudRenderContext.popMatrix2();
      return max3 * serverKeybindsEntry;
   }

   private static void renderEntry(float value, float value2, float value3, ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry) {
      float value4 = entryWidth(serverKeybindsEntry);
      float value5 = keyWidth(serverKeybindsEntry);
      HudStyle.drawPanelBlur(value, value2, value4, 11.0F, value3, 3.5F, dev.wtfpolar.overlay.render.ShapeDrawing.ShapeDrawingEntry.LOW);
      float size2 = value + 2.0F + 8.0F + (serverKeybindsEntry.itemStacks == null ? 0.0F : (serverKeybindsEntry.itemStacks.size() - 1) * 9.5F) + 1.0F;
      float value6 = size2 + 0.25F;
      float size3 = value
         + (value6 - value - 8.0F - (serverKeybindsEntry.itemStacks == null ? 0.0F : (serverKeybindsEntry.itemStacks.size() - 1) * 9.5F)) / 2.0F;
      if (serverKeybindsEntry.itemStacks != null) {
         for (int index = 0; index < serverKeybindsEntry.itemStacks.size(); index++) {
            ItemRenderCache.drawItem(
               serverKeybindsEntry.itemStacks.get(index),
               Math.round((size3 + index * 9.5F) * 2.0F) / 2.0F,
               Math.round((value2 + 5.5F - 4.0F) * 2.0F) / 2.0F,
               8.0F,
               ItemDrawOptions.noDecorations(value3)
            );
         }
      } else if (serverKeybindsEntry.itemStack6 != null && !serverKeybindsEntry.itemStack6.isEmpty()) {
         float value7 = Math.round(size3 * 2.0F) / 2.0F;
         float value8 = Math.round((value2 + 5.5F - 4.0F) * 2.0F) / 2.0F;
         ItemRenderCache.drawItem(serverKeybindsEntry.itemStack6, value7, value8, 8.0F, ItemDrawOptions.noDecorations(value3));
      }

      if (serverKeybindsEntry.count > 0) {
         String value7 = Integer.toString(serverKeybindsEntry.count);
         float value8 = 5.0F;
         float value9 = FontText.textWidth(FontFace.SEMI, value7, value8);
         float value10 = size3 + 8.0F - value9;
         float value11 = value2 + 5.5F + 4.0F - value8;
         int count2 = Colors.lerpArgb(HudStyle.textColor(1.0F), -16777216, 0.1F);
         FontText.drawText(
            FontFace.SEMI, value7, value10, value11, value8, UiTheme.withAlpha(count2, value3)
         );
      }

      float value7 = value6 + (value + value4 - value6 - value5) / 2.0F;
      float value8 = HudStyle.rowHeight(value2);
      float value9 = serverKeybindsEntry.animation.floatValue();
      if (value9 < 0.999F) {
         FontText.drawText(
            FontFace.SEMI,
            serverKeybindsEntry.text,
            value7,
            value8,
            6.0F,
            UiTheme.withAlpha(HudStyle.textColor(1.0F), value3 * (1.0F - value9))
         );
      }

      if (value9 > 0.001F && !serverKeybindsEntry.text2.isEmpty()) {
         int value10 = Colors.lerpArgb(-16711936, -65536, serverKeybindsEntry.itemCooldownManager);
         FontText.drawText(
            FontFace.SEMI,
            serverKeybindsEntry.text2,
            value7,
            value8,
            6.0F,
            UiTheme.withAlpha(value10, value3 * value9)
         );
      }
   }

   private static void collect(MinecraftClient minecraftClient) {
      serverKeybindsEntrys.clear();
      serverKeybindsEntryByKey.values().forEach(value -> value.visible = false);
      if (minecraftClient.player != null) {
         for (ServerHelperModule.ServerHelperEntry serverHelperEntry : ServerHelperModule.getInstance2().collectActive()) {
            if (serverHelperEntry.getKeybindSetting().isBound() && serverHelperEntry.getKeybindSetting().isVisible()) {
               ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry = serverKeybindsEntryByKey.computeIfAbsent(serverHelperEntry.getKeybindSetting().getKeyName(), ServerKeybindsHud.ServerKeybindsEntry::new);
               refreshStacks(minecraftClient, serverKeybindsEntry, serverHelperEntry);
            }
         }

      }

      boolean values2 = serverKeybindsEntryByKey.values().stream().anyMatch(value -> value.visible);
      if (!values2 && HudRenderContext.isVisible()) {
         Object[][] objectArrayArray = new Object[][]{
            {"R", Items.NETHERITE_SCRAP, 4}, {"F", Items.ENDER_EYE, 16}, {"V", Items.PHANTOM_MEMBRANE, 8}, {"X", Items.FIRE_CHARGE, 12}
         };

         for (Object[] objectArray : objectArrayArray) {
            ServerKeybindsHud.ServerKeybindsEntry ifAbsent = serverKeybindsEntryByKey.computeIfAbsent(
               "preview:" + objectArray[0], it -> new ServerKeybindsHud.ServerKeybindsEntry((String)objectArray[0])
            );
            ifAbsent.itemStack6 = new ItemStack((Item)objectArray[1]);
            ifAbsent.count = (Integer)objectArray[2];
            ifAbsent.flag = false;
            ifAbsent.visible = true;
         }
      }

      for (ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry : serverKeybindsEntryByKey.values()) {
         if (serverKeybindsEntry.visible || serverKeybindsEntry.visibilityAnimation.floatValue() > 0.001) {
            serverKeybindsEntrys.add(serverKeybindsEntry);
         }
      }

      serverKeybindsEntryByKey.entrySet()
         .removeIf(
            it -> !it.getValue().visible
               && it.getValue().visibilityAnimation.floatValue() <= 0.001
               && it.getValue().visibilityAnimation.isFinished()
         );
      serverKeybindsEntrys.sort(
         Comparator.<ServerKeybindsHud.ServerKeybindsEntry>comparingInt(value -> value.flag ? 1 : 0)
            .thenComparingDouble(it -> -(8.0F + FontText.textWidth(FontFace.SEMI, it.text, 6.0F)))
      );

      for (ServerKeybindsHud.ServerKeybindsEntry serverKeybindsEntry : serverKeybindsEntrys) {
         serverKeybindsEntry.visibilityAnimation.update();
         serverKeybindsEntry.visibilityAnimation.animateTo(serverKeybindsEntry.visible ? 1.0 : 0.0, 0.6, Easings.EASE_OUT_QUART);
         serverKeybindsEntry.animation.update();
         serverKeybindsEntry.animation.animateTo(serverKeybindsEntry.flag ? 1.0 : 0.0, 0.35, Easings.EASE_OUT_QUART);
      }
   }

   private static final class ServerKeybindsEntry extends DraggableHudElement {
      final String text;
      ItemStack itemStack6;
      ArrayList<ItemStack> itemStacks;
      int count;
      boolean flag;
      float itemCooldownManager;
      String text2 = "";
      final Animation animation = new Animation();

      ServerKeybindsEntry(String text3) {
         this.text = text3;
      }
   }
}
