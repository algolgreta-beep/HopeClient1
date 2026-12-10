package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.util.ServerItemType;
import dev.wtfpolar.overlay.render.ThemeColors;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.module.render.InterfaceModule;
import dev.wtfpolar.overlay.render.Render2D;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectCategory;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

public final class PotionsHud {
   private static final Set<RegistryEntry<StatusEffect>> statusEffects = Set.of(
      StatusEffects.STRENGTH,
      StatusEffects.SPEED,
      StatusEffects.FIRE_RESISTANCE,
      StatusEffects.RESISTANCE,
      StatusEffects.ABSORPTION,
      StatusEffects.REGENERATION
   );
   private static final List<RegistryEntry<StatusEffect>> statusEffects2 = List.of(
      StatusEffects.SPEED,
      StatusEffects.STRENGTH,
      StatusEffects.REGENERATION,
      StatusEffects.FIRE_RESISTANCE,
      StatusEffects.WATER_BREATHING,
      StatusEffects.POISON
   );
   private static final PotionsHud.PotionsEntry potionsEntry = new PotionsHud.PotionsEntry("Example Potion", 0);
   private static long time;
   private static int count;
   private static final Map<ServerItemType, PotionsHud.PotionsEntry> potionsEntryByKey = new EnumMap<>(ServerItemType.class);
   private static final Map<ServerItemType, Long> longByKey = new EnumMap<>(ServerItemType.class);
   private static final Map<RegistryEntry<StatusEffect>, PotionsHud.PotionsEntry> statusEffectByKey = new IdentityHashMap<>();
   private static final List<PotionsHud.PotionsEntry> potionsEntrys = new ArrayList<>();
   private static final Animation animation = new Animation();
   private static final Animation animation2 = new Animation();
   private static final Animation animation3 = new Animation();
   private static final Animation animation4 = new Animation();
   private static float floatValue2;
   private static float max2;

   private static float entryWidth(PotionsHud.PotionsEntry potionsEntry2) {
      return FontText.textWidth(FontFace.SEMI_BOLD, potionsEntry2.value2, 6.0F)
         + FontText.textWidth(FontFace.SEMI_BOLD, potionsEntry2.text2, 6.0F);
   }

   private static void collect(MinecraftClient minecraftClient) {
      potionsEntrys.clear();
      statusEffectByKey.values().forEach(value3 -> value3.visible = false);
      if (minecraftClient.player != null) {
         for (StatusEffectInstance statusEffectInstance : minecraftClient.player.getStatusEffects()) {
            PotionsHud.PotionsEntry ifAbsent = statusEffectByKey.computeIfAbsent(statusEffectInstance.getEffectType(), PotionsHud.PotionsEntry::new);
            int currentAmplifier = statusEffectInstance.getAmplifier();
            if (currentAmplifier != ifAbsent.count3) {
               ifAbsent.count3 = currentAmplifier;
               ifAbsent.text2 = currentAmplifier > 0 ? " " + (currentAmplifier + 1) : "";
            }

            ifAbsent.statusEffectInstance3 = statusEffectInstance;
            ifAbsent.text3 = formatDuration(statusEffectInstance);
            ifAbsent.visible = true;
         }
      }

      collectServerItems(minecraftClient);

      for (PotionsHud.PotionsEntry potionsEntry2 : statusEffectByKey.values()) {
         if (potionsEntry2.visible || potionsEntry2.visibilityAnimation.floatValue() > 0.001) {
            potionsEntrys.add(potionsEntry2);
         }
      }

      for (PotionsHud.PotionsEntry potionsEntry2 : potionsEntryByKey.values()) {
         if (potionsEntry2.visible || potionsEntry2.visibilityAnimation.floatValue() > 0.001) {
            potionsEntrys.add(potionsEntry2);
         }
      }

      statusEffectByKey.entrySet()
         .removeIf(
            it -> !it.getValue().visible
               && it.getValue().visibilityAnimation.floatValue() <= 0.001
               && it.getValue().visibilityAnimation.isFinished()
         );
      potionsEntryByKey.entrySet()
         .removeIf(
            it -> !it.getValue().visible
               && it.getValue().visibilityAnimation.floatValue() <= 0.001
               && it.getValue().visibilityAnimation.isFinished()
         );
      potionsEntry.visible = potionsEntrys.isEmpty() && HudRenderContext.isVisible();
      if (potionsEntry.visible) {
         long currentTimeMillis2 = System.currentTimeMillis();
         float ifAbsent = (float)(10000L - (currentTimeMillis2 - time)) / 1000.0F;
         if (ifAbsent <= 0.0F) {
            time = currentTimeMillis2;
            count++;
            ifAbsent = 10.0F;
         }

         potionsEntry.statusEffectInstance3 = new StatusEffectInstance(statusEffects2.get(count % statusEffects2.size()), (int)Math.ceil(Math.max(1.0F, ifAbsent)) * 20, 0);
         potionsEntry.text3 = formatDuration(potionsEntry.statusEffectInstance3);
      } else {
         time = 0L;
      }

      if (potionsEntry.visible || potionsEntry.visibilityAnimation.floatValue() > 0.001) {
         potionsEntrys.add(potionsEntry);
      }

      potionsEntrys.sort(
         Comparator.<PotionsHud.PotionsEntry, Integer>comparing(value3 -> value3.count2)
            .thenComparing(Comparator.<PotionsHud.PotionsEntry>comparingDouble(it -> entryWidth(it)).reversed())
      );

      for (PotionsHud.PotionsEntry potionsEntry2 : potionsEntrys) {
         potionsEntry2.visibilityAnimation.update();
         potionsEntry2.visibilityAnimation.animateTo(potionsEntry2.visible ? 1.0 : 0.0, 0.6, Easings.EASE_OUT_QUART);
      }
   }

   static {
      animation2.resetTo(1.0);
   }

   private static String formatDuration(StatusEffectInstance statusEffectInstance) {
      if (statusEffectInstance.isInfinite()) {
         return "INF";
      }

      int duration = statusEffectInstance.getDuration() / 20;
      int count5 = duration / 60;
      int count6 = duration % 60;
      return count5 > 0 ? count5 + "м " + count6 + "с" : count6 + "с";
   }

   public static float renderList(MinecraftClient minecraftClient, float value3, float value4) {
      collect(minecraftClient);
      float value5 = HudStyle.titleWidth("Potions");
      float value6 = 0.0F;
      float value7 = 0.0F;
      float value8 = 13.0F;

      for (PotionsHud.PotionsEntry potionsEntry2 : potionsEntrys) {
         value6 = Math.max(value6, HudStyle.contentWidth(8.0F, nameWidth(potionsEntry2)));
         value7 = Math.max(value7, HudStyle.paddedWidth(entryWidth(potionsEntry2)));
         value8 += 14.0F * potionsEntry2.visibilityAnimation.floatValue();
      }

      float value9 = value6 + (value6 > 0.0F && value7 > 0.0F ? 2.0F : 0.0F) + value7;
      float potionsEntry2 = Math.max(value5, Math.max(value9, 1.0F));
      boolean empty = !potionsEntrys.isEmpty() || HudRenderContext.isVisible();
      animation.update();
      animation.animateTo(empty ? 1.0 : 0.0, 0.4, Easings.EASE_OUT_QUART);
      animation2.update();
      if (!potionsEntrys.isEmpty()) {
         animation2.animateTo(Math.max(potionsEntry2, 1.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      animation3.update();
      if (!potionsEntrys.isEmpty()) {
         animation3.animateTo(Math.max(potionsEntry2, 1.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      animation4.update();
      if (!potionsEntrys.isEmpty()) {
         animation4.animateTo(Math.max(value6, 0.0F), 0.6, Easings.EASE_OUT_QUART);
      }

      floatValue2 = animation2.floatValue();
      max2 = Math.max(value8, 1.0F);
      float value10 = animation.floatValue();
      if (value10 <= 0.001F) {
         return 0.0F;
      }

      float[] floatArray = HudManager.getPosition("potions", value3 - floatValue2, value4);
      float value11 = floatArray[0];
      float value12 = floatArray[1];
      HudManager.register("potions", value11, value12, floatValue2, max2);
      HudRenderContext.pushTranslate(value11 + floatValue2 / 2.0F, value12 + max2 / 2.0F, value10);
      HudStyle.drawHeader(value11, value12, Math.max(animation3.floatValue(), 1.0F), value10, HudIcons.POTIONS, "Potions");
      float value13 = value12 + 15.0F;

      for (PotionsHud.PotionsEntry potionsEntry3 : potionsEntrys) {
         renderEntry(value11, value13, value10, potionsEntry3);
         value13 += 13.0F * potionsEntry3.visibilityAnimation.floatValue();
      }

      HudRenderContext.popMatrix2();
      return max2 * value10 + 8.0F * value10;
   }

   public static void onServerItem(ServerItemType serverItemType, BlockPos blockPos) {
      MinecraftClient minecraftClient = MinecraftClient.getInstance();
      if (minecraftClient.player != null && !(minecraftClient.player.getBoundingBox().squaredMagnitude(blockPos.toCenterPos()) > 16.0)) {
         longByKey.put(serverItemType, System.currentTimeMillis());
      }
   }

   static int effectOrder(RegistryEntry<StatusEffect> registryEntry) {
      if (statusEffects.contains(registryEntry)) {
         return 0;
      } else {
         StatusEffectCategory category = registryEntry.value().getCategory();
         if (category == StatusEffectCategory.BENEFICIAL) {
            return 1;
         } else {
            return category == StatusEffectCategory.NEUTRAL ? 2 : 3;
         }
      }
   }

   private PotionsHud() {
   }

   private static float nameWidth(PotionsHud.PotionsEntry potionsEntry2) {
      return FontText.textWidth(FontFace.SEMI_BOLD, potionsEntry2.text3, 6.0F);
   }

   private static void collectServerItems(MinecraftClient minecraftClient) {
      Map<ServerItemType, Boolean> enumMap = new EnumMap<>(ServerItemType.class);
      potionsEntryByKey.forEach((serverItemType, value3) -> enumMap.put(serverItemType, value3.visible));
      potionsEntryByKey.values().forEach(value3 -> value3.visible = false);
      if (minecraftClient.player != null && InterfaceModule.getInstance2().showDonatePotions.isChecked() && ServerItemType.isEnabled2()) {
         for (ServerItemType serverItemType2 : ServerItemType.values()) {
            StatusEffectInstance statusEffectInstance = null;

            for (ServerItemType.ServerItemTypeEntry serverItemTypeEntry : serverItemType2.getServerItemTypeEntrys()) {
               StatusEffectInstance statusEffectInstance2 = minecraftClient.player.getStatusEffect(serverItemTypeEntry.effect());
               if (statusEffectInstance2 == null || !ServerItemType.colorClose(statusEffectInstance2.getAmplifier(), serverItemTypeEntry.amplifier())) {
                  statusEffectInstance = null;
                  break;
               }

               if (statusEffectInstance == null || statusEffectInstance2.getDuration() > statusEffectInstance.getDuration()) {
                  statusEffectInstance = statusEffectInstance2;
               }
            }

            boolean orDefault = enumMap.getOrDefault(serverItemType2, false) || System.currentTimeMillis() - longByKey.getOrDefault(serverItemType2, 0L) < 3000L;
            if (statusEffectInstance != null && orDefault) {
               PotionsHud.PotionsEntry serverItemTypeEntry = potionsEntryByKey.computeIfAbsent(serverItemType2, serverItemType3 -> {
                  PotionsHud.PotionsEntry potionsEntry3 = new PotionsHud.PotionsEntry(serverItemType3.getString2(), 0);
                  potionsEntry3.text4 = serverItemType3.getText2();
                  return potionsEntry3;
               });

               for (ServerItemType.ServerItemTypeEntry serverItemTypeEntry2 : serverItemType2.getServerItemTypeEntrys()) {
                  PotionsHud.PotionsEntry potionsEntry2 = statusEffectByKey.get(serverItemTypeEntry2.effect());
                  if (potionsEntry2 != null) {
                     potionsEntry2.visible = false;
                  }
               }

               serverItemTypeEntry.statusEffectInstance3 = statusEffectInstance;
               serverItemTypeEntry.text3 = formatDuration(statusEffectInstance);
               serverItemTypeEntry.visible = true;
            }
         }
      }
   }

   private static void renderEntry(float value3, float value4, float value5, PotionsHud.PotionsEntry potionsEntry2) {
      float alpha = potionsEntry2.visibilityAnimation.floatValue() * value5;
      if (alpha <= 0.001F) {
         return;
      }
      float x = value3 - HudStyle.slideOffset(alpha);
      float w = Math.max(animation3.floatValue(), 1.0F);
      float textY = HudStyle.rowHeight(value4);
      boolean harmful = potionsEntry2.statusEffectInstance3 != null
              && potionsEntry2.statusEffectInstance3.getEffectType().value().getCategory() == StatusEffectCategory.HARMFUL;
      HudStyle.drawRow(x, value4, w, alpha, harmful ? 0xFFFF5A5A : ThemeColors.count4);
      if (potionsEntry2.statusEffectInstance3 != null) {
         Render2D.pushAlpha(alpha);
         Render2D.drawEffectIconWhite(potionsEntry2.statusEffectInstance3.getEffectType(), x + 5.5F, value4 + 1.5F, 8.0F);
         Render2D.popAlpha();
      }
      float nameX = x + 16.0F;
      if (potionsEntry2.text4 != null) {
         FontText.drawFormatted(FontFace.SEMI_BOLD, potionsEntry2.text4, nameX, textY, 6.0F, UiTheme.withAlpha(-1, alpha));
      } else {
         FontText.drawText(FontFace.SEMI_BOLD, potionsEntry2.value2, nameX, textY, 6.0F,
                 UiTheme.withAlpha(harmful ? -44976 : HudStyle.textColor(1.0F), alpha));
      }
      if (!potionsEntry2.text2.isEmpty()) {
         FontText.drawText(FontFace.SEMI_BOLD, potionsEntry2.text2,
                 nameX + FontText.textWidth(FontFace.SEMI_BOLD, potionsEntry2.value2, 6.0F), textY, 6.0F,
                 UiTheme.withAlpha(ThemeColors.count4, alpha));
      }
      if (potionsEntry2.text3 != null && !potionsEntry2.text3.isEmpty()) {
         HudStyle.drawBadge(x + w - 2.0F, value4, potionsEntry2.text3, alpha);
      }
   }

   private static final class PotionsEntry extends DraggableHudElement {
      final String value2;
      String text2 = "";
      String text3 = "";
      StatusEffectInstance statusEffectInstance3;
      final int count2;
      int count3 = -1;
      Text text4;

      PotionsEntry(String text5, int count5) {
         this.value2 = text5;
         this.count2 = count5;
      }

      PotionsEntry(RegistryEntry<StatusEffect> registryEntry) {
         this.value2 = registryEntry.value().getName().getString();
         this.count2 = PotionsHud.effectOrder(registryEntry);
      }
   }
}
