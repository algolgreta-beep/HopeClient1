package dev.wtfpolar.overlay.util;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.ui.hud.HudIcons;
import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.ui.hud.HudRenderContext;
import dev.wtfpolar.overlay.ui.hud.HudStyle;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.module.combat.AttackAuraModule;
import dev.wtfpolar.mixin.overlay.BossBarHudMixin;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.storage.FriendStore;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import dev.wtfpolar.overlay.MinecraftAccess;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.RotationAngles;
import dev.wtfpolar.overlay.module.player.ServerHelperModule;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.UUID;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.PotionContentsComponent;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.entity.projectile.thrown.ThrownItemEntity;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class TargetHudStyle implements MinecraftAccess {
   private static final EquipmentSlot[] equipmentSlots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final HashMap<String, Item> itemByKey = new HashMap<>();
   private static final HashMap<String, Item> itemByKey2 = new HashMap<>();
   private static final HashMap<Item, Integer> integerByKey = new HashMap<>();
   private static final HashMap<Item, Long> longByKey = new HashMap<>();
   private static final HashMap<UUID, TargetHudStyle.TargetHudStyleEntry2> targetHudStyleEntry2ByKey = new HashMap<>();
   private static final HashSet<Integer> integers = new HashSet<>();
   private static final Animation animation = new Animation();
   private static final Animation animation2 = new Animation();
   private static final Animation animation3 = new Animation();
   private static final Animation animation4 = new Animation();
   private static final Animation animation5 = new Animation();
   private static final Animation animation6 = new Animation();
   private static final Animation animation7 = new Animation();
   private static UUID uuid;
   private static long time;
   private static boolean flag;
   private static long time2;
   private static ClientWorld clientWorld;
   private static TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry2;

   private static void tickTarget(MinecraftClient minecraftClient) {
      if (minecraftClient.player != null && minecraftClient.world != null) {
         if (minecraftClient.world != clientWorld) {
            clientWorld = minecraftClient.world;
            uuid = null;
            flag = false;
            targetHudStyleEntry2ByKey.clear();
         }

         long currentTimeMillis2 = System.currentTimeMillis();
         if (uuid != null && minecraftClient.inGameHud != null) {
            if (!((BossBarHudMixin)minecraftClient.inGameHud.getBossBarHud()).getEvents().isEmpty()) {
               flag = true;
               time2 = 0L;
            } else if (flag && time2 == 0L) {
               time2 = currentTimeMillis2;
            } else if (flag && currentTimeMillis2 - time2 > 2000L) {
               uuid = null;
               flag = false;
               time2 = 0L;
               targetHudStyleEntry2ByKey.clear();
            }
         }

         PlayerEntity playerEntity = AttackAuraModule.getInstance().isEnabled()
               && AttackAuraModule.getInstance().getTarget() instanceof PlayerEntity playerEntity2
            ? playerEntity2
            : null;
         if (playerEntity != null && !FriendStore.isFriend2(playerEntity.getGameProfile().name())) {
            time = currentTimeMillis2;
            if (!playerEntity.getUuid().equals(uuid)) {
               uuid = playerEntity.getUuid();
               flag = false;
               time2 = 0L;
            }
         }

         boolean equals2 = uuid != null && uuid.equals(minecraftClient.player.getUuid());
         if (playerEntity != null || !HudRenderContext.isVisible() || uuid != null && !equals2) {
            if (uuid != null
               && (!equals2 || HudRenderContext.isVisible())
               && (playerEntity != null || currentTimeMillis2 - time <= 3000L || flag || HudRenderContext.isVisible())) {
               PlayerEntity playerEntity3 = null;

               for (PlayerEntity playerEntity4 : minecraftClient.world.getPlayers()) {
                  if (playerEntity4.getUuid().equals(uuid)) {
                     playerEntity3 = playerEntity4;
                  }
               }

               if (playerEntity3 != null && EntityUtils.getScoreboardHealth(playerEntity3) <= 0.0F) {
                  targetHudStyleEntry2ByKey.clear();
                  uuid = null;
               } else if (playerEntity3 != null || targetHudStyleEntry2ByKey.containsKey(uuid)) {
                  if (playerEntity3 != null) {
                     targetHudStyleEntry2ByKey.computeIfAbsent(uuid, TargetHudStyle.TargetHudStyleEntry2::new).updateFrom(minecraftClient, playerEntity3, currentTimeMillis2);
                  }

                  targetHudStyleEntry2ByKey.keySet().removeIf(uUID -> !uUID.equals(uuid));
                  updateEntry(minecraftClient, currentTimeMillis2);
               }
            } else {
               targetHudStyleEntry2ByKey.clear();
               uuid = null;
            }
         } else {
            uuid = minecraftClient.player.getUuid();
            targetHudStyleEntry2ByKey.computeIfAbsent(uuid, TargetHudStyle.TargetHudStyleEntry2::new).updateFrom(minecraftClient, minecraftClient.player, currentTimeMillis2);
            targetHudStyleEntry2ByKey.get(uuid).name2 = "Example Player";
         }
      }
   }

   private static boolean isOf2(ItemStack itemStack) {
      return hasPositiveEffect(itemStack) && cooldownTicks(itemStack) <= 0
         || itemStack.isOf(Items.ENCHANTED_GOLDEN_APPLE)
         || itemStack.isOf(Items.GOLDEN_APPLE)
         || itemStack.isOf(Items.GOLDEN_CARROT);
   }

   public static void markUsed(Item item) {
      longByKey.put(item, System.currentTimeMillis());
   }

   private static void updateEntry(MinecraftClient minecraftClient, long time4) {
      TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22 = uuid == null ? null : targetHudStyleEntry2ByKey.get(uuid);
      if (targetHudStyleEntry22 != null) {
         for (Entity entity : minecraftClient.world.getEntities()) {
            if (entity instanceof ProjectileEntity projectileEntity && !integers.contains(entity.getId()) && projectileEntity.getOwner() != null) {
               integers.add(entity.getId());
               if (projectileEntity.getOwner().getUuid().equals(uuid)) {
                  if (entity instanceof ThrownItemEntity thrownItemEntity && !thrownItemEntity.getStack().isEmpty()) {
                     targetHudStyleEntry22.markItemUsed(thrownItemEntity.getStack().getItem(), time4);
                  } else if (entity.getType() == EntityType.WIND_CHARGE) {
                     targetHudStyleEntry22.markItemUsed(Items.WIND_CHARGE, time4);
                  } else if (entity.getType() == EntityType.SMALL_FIREBALL) {
                     targetHudStyleEntry22.markItemUsed(Items.FIRE_CHARGE, time4);
                  }
               }
            }
         }

         if (integers.size() > 256) {
            integers.clear();
         }
      }
   }

   static {
      integerByKey.put(Items.DRIED_KELP, 10);
      integerByKey.put(Items.NETHERITE_SCRAP, 10);
      integerByKey.put(Items.SNOWBALL, 20);
      integerByKey.put(Items.ENDER_EYE, 60);
      integerByKey.put(Items.FIRE_CHARGE, 60);
      integerByKey.put(Items.SUGAR, 60);
      integerByKey.put(Items.ENCHANTED_GOLDEN_APPLE, 150);
      integerByKey.put(Items.GOLDEN_APPLE, 30);
      integerByKey.put(Items.GOLDEN_CARROT, 30);
      itemByKey2.put("minecraft:entity.illusioner.mirror_move", Items.ENDER_EYE);
      itemByKey.put("minecraft:entity.blaze.shoot", Items.FIRE_CHARGE);
      itemByKey.put("minecraft:entity.wind_charge.throw", Items.WIND_CHARGE);
   }

   public static void setFlags(boolean flag3, boolean flag4) {
      TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22 = uuid == null ? null : targetHudStyleEntry2ByKey.get(uuid);
      if (targetHudStyleEntry22 != null) {
         Item item = flag3 ? Items.NETHERITE_SCRAP : Items.DRIED_KELP;
         if (System.currentTimeMillis() - longByKey.getOrDefault(item, 0L) >= 2500L) {
            targetHudStyleEntry22.markItemUsed(item, System.currentTimeMillis());
            TargetHudStyle.TargetHudStyleEntry targetHudStyleEntry = targetHudStyleEntry22.targetHudStyleEntryByKey.get(item);
            if (targetHudStyleEntry != null) {
               targetHudStyleEntry.count2 = flag4 ? 15 : 10;
            }
         }
      }
   }

   public static void setTarget(PlayerEntity playerEntity) {
      uuid = playerEntity.getUuid();
   }

   private static float armorHeight(MinecraftClient minecraftClient, TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22) {
      float value2 = 0.0F;
      if (minecraftClient.player != null && targetHudStyleEntry22.vec3d != null) {
         double x2 = targetHudStyleEntry22.vec3d.x - minecraftClient.player.getX();
         double z2 = targetHudStyleEntry22.vec3d.z - minecraftClient.player.getZ();
         if (x2 * x2 + z2 * z2 >= 0.01) {
            value2 = (float)Math.toDegrees(Math.atan2(z2, x2)) - 90.0F - RotationAngles.wrapDegrees2();
         }
      }

      animation7.update();
      animation7.animateTo(animation7.floatValue() + MathHelper.wrapDegrees(value2 - animation7.floatValue()), 0.25, Easings.EASE_OUT_QUART);
      return animation7.floatValue();
   }

   private static void drawUsedItems(TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22, float value2, float value3, float value4) {
      if (!(value4 <= 0.001F) && !targetHudStyleEntry22.targetHudStyleEntryByKey.isEmpty()) {
         float value5 = HudStyle.slideOffset(value4);
         ArrayList<TargetHudStyle.TargetHudStyleEntry> arrayList = new ArrayList<>(targetHudStyleEntry22.targetHudStyleEntryByKey.values());

         for (int index = 0; index < arrayList.size(); index++) {
            TargetHudStyle.TargetHudStyleEntry targetHudStyleEntry = arrayList.get(arrayList.size() - 1 - index);
            float value6 = value2 + index * 15.0F - value5;
            HudStyle.drawPanelUniform(value6, value3, 13.0F, 13.0F, value4, 3.0F);
            ItemRenderCache.drawItem(
               targetHudStyleEntry.itemStack2,
               Math.round((value6 + 2.1F) * 2.0F) / 2.0F,
               Math.round((value3 + 2.1F) * 2.0F) / 2.0F,
               8.8F,
               ItemDrawOptions.noDecorations(value4).glint(GlintMode.OFF)
            );
            if (targetHudStyleEntry.itemStack2.getCount() > 1) {
               FontText.drawText(
                  FontFace.SEMI_BOLD,
                  String.valueOf(targetHudStyleEntry.itemStack2.getCount()),
                  value6
                     + 13.0F
                     - 1.5F
                     - FontText.textWidth(FontFace.SEMI_BOLD, String.valueOf(targetHudStyleEntry.itemStack2.getCount()), 5.0F),
                  value3 + 7.0F,
                  5.0F,
                  UiTheme.withAlpha(HudStyle.textColor(1.0F), value4)
               );
            }

            int count4 = targetHudStyleEntry.remainingTicks(System.currentTimeMillis());
            if (count4 > 0) {
               String text = count4 > 99 ? "99" : String.valueOf(count4);
               float value7 = FontText.textWidth(FontFace.SEMI_BOLD, text, 6.5F);
               FontText.drawText(
                  FontFace.SEMI_BOLD,
                  text,
                  value6 + (13.0F - value7) / 2.0F,
                  value3 + 11.0F,
                  6.5F,
                  UiTheme.withAlpha(-50384, value4 * 0.9F)
               );
            }
         }
      }
   }

   public static void onPlayerMove(PlayerEntity playerEntity, double amount, double amount2, double amount3, String text) {
      if (uuid != null && targetHudStyleEntry2ByKey.get(uuid) != null) {
         PlayerEntity playerEntity2 = null;

         for (PlayerEntity playerEntity3 : playerEntity.getEntityWorld().getPlayers()) {
            if (playerEntity3.getUuid().equals(uuid)) {
               playerEntity2 = playerEntity3;
            }
         }

         if (playerEntity2 != null) {
            Item item = itemByKey2.get(text);
            if (item == null) {
               Item item2 = itemByKey.get(text);
               if (item2 != null) {
                  if (System.currentTimeMillis() - longByKey.getOrDefault(item2, 0L) >= 2500L) {
                     if (!(playerEntity2.squaredDistanceTo(amount, amount2, amount3) > 36.0)
                        && !(
                           playerEntity2.squaredDistanceTo(amount, amount2, amount3)
                              > playerEntity.squaredDistanceTo(amount, amount2, amount3)
                        )) {
                        targetHudStyleEntry2ByKey.get(uuid).markItemUsed(item2, System.currentTimeMillis());
                     }
                  }
               }
            } else if (System.currentTimeMillis() - longByKey.getOrDefault(item, 0L) >= 2500L) {
               if (!(playerEntity.squaredDistanceTo(amount, amount2, amount3) > 36.0)
                  && !(
                     playerEntity.squaredDistanceTo(amount, amount2, amount3)
                        > playerEntity2.squaredDistanceTo(amount, amount2, amount3)
                  )) {
                  targetHudStyleEntry2ByKey.get(uuid).markItemUsed(item, System.currentTimeMillis());
               }
            }
         }
      }
   }

   private static int cooldownTicks(ItemStack itemStack) {
      for (ServerHelperModule.ServerHelperEntry serverHelperEntry : ServerHelperModule.getInstance2().collectActive()) {
         if (serverHelperEntry.getKeybindSetting().isVisible() && serverHelperEntry.matches(itemStack)) {
            return 3;
         }
      }

      return 0;
   }

   public static void render2(MinecraftClient minecraftClient, float value2, float value3) {
      tickTarget(minecraftClient);
      TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22 = uuid == null ? null : targetHudStyleEntry2ByKey.get(uuid);
      if (targetHudStyleEntry22 != null) {
         targetHudStyleEntry2 = targetHudStyleEntry22;
      }

      animation2.update();
      animation2.animateTo(targetHudStyleEntry22 != null ? 1.0 : 0.0, 0.6, Easings.EASE_OUT_QUART);
      animation6.update();
      animation6.animateTo(targetHudStyleEntry22 != null && !targetHudStyleEntry22.targetHudStyleEntryByKey.isEmpty() ? 1.0 : 0.0, 0.6, Easings.EASE_OUT_QUART);
      animation.update();
      animation.animateTo(
         targetHudStyleEntry22 == null && !(animation2.floatValue() > 0.001F) && !(animation6.floatValue() > 0.001F) ? 0.0 : 1.0, 0.4, Easings.EASE_OUT_QUART
      );
      if (targetHudStyleEntry2 != null) {
         TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry23 = targetHudStyleEntry2;
         float value4 = entryWidth(targetHudStyleEntry23);
         float targetValue = healthWidth(targetHudStyleEntry23);
         float value5 = Math.max(value4 + 2.0F + targetValue, targetHudStyleEntry23.targetHudStyleEntryByKey.size() * 15.0F - 2.0F);
         float targetValue2 = Math.max(Math.max(HudStyle.titleWidth("Target"), value5), 1.0F);
         animation3.update();
         animation3.animateTo(targetValue2, 0.6, Easings.EASE_OUT_QUART);
         animation4.update();
         animation4.animateTo(targetValue2, 0.6, Easings.EASE_OUT_QUART);
         animation5.update();
         animation5.animateTo(targetValue, 0.6, Easings.EASE_OUT_QUART);
         float value6 = animation3.floatValue();
         float value7 = Math.max(13.0F + 14.0F * animation2.floatValue() + 17.0F * animation6.floatValue(), 1.0F);
         float value8 = animation.floatValue();
         if (!(value8 <= 0.001F)) {
            float[] floatArray = HudManager.getPosition("Target", value2, value3);
            HudManager.register("Target", floatArray[0], floatArray[1], value6, value7);
            HudRenderContext.pushTranslate(floatArray[0] + value6 / 2.0F, floatArray[1] + value7 / 2.0F, value8);
            HudStyle.drawHeader(
               floatArray[0], floatArray[1], Math.max(animation4.floatValue(), 1.0F), value8, HudIcons.ENVIRONMENT, "Target"
            );
            renderEntry(minecraftClient, targetHudStyleEntry23, floatArray[0], floatArray[1] + 15.0F, value4, targetValue, animation2.floatValue() * value8);
            drawUsedItems(targetHudStyleEntry23, floatArray[0], floatArray[1] + 15.0F + 13.0F * animation2.floatValue() - 1.0F, animation6.floatValue() * value8);
            HudRenderContext.popMatrix2();
         }
      }
   }

   private static int armorCount(TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22) {
      int count4 = 0;

      for (int index = 0; index < 4; index++) {
         if (!targetHudStyleEntry22.itemStacks[index].isEmpty()) {
            count4++;
         }
      }

      return count4;
   }

   private static int getOrDefault2(ItemStack itemStack) {
      return hasPositiveEffect(itemStack) ? 15 : integerByKey.getOrDefault(itemStack.getItem(), 0);
   }

   private static boolean hasPositiveEffect(ItemStack itemStack) {
      for (StatusEffectInstance statusEffectInstance : itemStack.getOrDefault(DataComponentTypes.POTION_CONTENTS, PotionContentsComponent.DEFAULT).getEffects()) {
         if (statusEffectInstance.getEffectType().getIdAsString().equals("minecraft:instant_health")) {
            return true;
         }
      }

      return false;
   }

   private static float healthWidth(TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22) {
      return HudStyle.paddedWidth(FontText.textWidth(FontFace.SEMI, (int)targetHudStyleEntry22.value + "HP", 6.0F));
   }

   private static void renderEntry(
      MinecraftClient minecraftClient,
      TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6
   ) {
      if (!(value6 <= 0.001F)) {
         float value7 = HudStyle.slideOffset(value6);
         float value8 = value2 - value7;
         float value9 = value2 + animation5.floatValue() + 2.0F - value7;
         value4 = Math.max(value4, animation4.floatValue() - animation5.floatValue() - 2.0F);
         float value10 = HudStyle.rowHeight(value3);
         float value11 = Math.round((value3 + 1.5F) * 2.0F) / 2.0F;
         HudStyle.drawHeaderPanel(value9, value3, value4, 11.0F, value6);
         if (targetHudStyleEntry22.identifier != null) {
            Render2D.drawImage4(
               targetHudStyleEntry22.identifier.toString(),
               Math.round((value9 + 2.0F) * 2.0F) / 2.0F,
               value11,
               8.0F,
               8.0F,
               3.0F,
               0.25F,
               0.125F,
               0.125F,
               0.25F,
               0.25F,
               UiTheme.withAlpha(-1, value6)
            );
         }

         FontText.drawText(
            FontFace.SEMI,
            targetHudStyleEntry22.name2,
            value9 + 12.5F,
            value10,
            6.0F,
            UiTheme.withAlpha(HudStyle.textColor(1.0F), value6)
         );
         float value12 = value9 + 12.5F + FontText.textWidth(FontFace.SEMI, targetHudStyleEntry22.name2, 6.0F) + 3.0F;

         for (int index = 0; index < 4; index++) {
            if (!targetHudStyleEntry22.itemStacks[index].isEmpty()) {
               ItemRenderCache.drawItem(
                  targetHudStyleEntry22.itemStacks[index],
                  Math.round((value12 - 0.5F) * 2.0F) / 2.0F,
                  value11,
                  8.0F,
                  ItemDrawOptions.noDecorations(value6).glint(GlintMode.OFF)
               );
               value12 += 7.0F;
            }
         }

         HudStyle.drawHeaderPanel(value8, value3, value5, 11.0F, value6);
         FontText.drawText(
            FontFace.SEMI,
            (int)targetHudStyleEntry22.value + "HP",
            value8 + 4.0F,
            value10,
            6.0F,
            UiTheme.withAlpha(HudStyle.textColor(1.0F), value6)
         );
      }
   }

   private TargetHudStyle() {
   }

   private static float entryWidth(TargetHudStyle.TargetHudStyleEntry2 targetHudStyleEntry22) {
      int count4 = armorCount(targetHudStyleEntry22);
      return 12.5F
         + FontText.textWidth(FontFace.SEMI, targetHudStyleEntry22.name2, 6.0F)
         + (count4 > 0 ? 3.0F + count4 * 7.0F - 1.0F : 0.0F)
         + 4.0F;
   }

   private static final class TargetHudStyleEntry {
      final ItemStack itemStack2;
      long time3;
      long count;
      int mainHandStack;
      int count2;

      int remainingTicks(long time4) {
         int count4 = this.count2 > 0 ? this.count2 : TargetHudStyle.getOrDefault2(this.itemStack2);
         return count4 != 0 && this.time3 != 0L ? Math.max((int)Math.ceil((count4 * 1000L - (time4 - this.time3)) / 1000.0), 0) : 0;
      }

      TargetHudStyleEntry(ItemStack itemStack, int count4) {
         this.itemStack2 = itemStack.copy();
         this.itemStack2.setDamage(0);
         this.mainHandStack = count4;
      }
   }

   private static final class TargetHudStyleEntry2 {
      final LinkedHashMap<Item, TargetHudStyle.TargetHudStyleEntry> targetHudStyleEntryByKey = new LinkedHashMap<>();
      final ItemStack[] itemStacks = new ItemStack[6];
      String name2 = "";
      Identifier identifier;
      float value;
      Vec3d vec3d;
      boolean flag2;
      int count3;
      ItemStack itemStack3 = ItemStack.EMPTY;

      void updateFrom(MinecraftClient minecraftClient, PlayerEntity playerEntity, long time4) {
         this.name2 = playerEntity.getName().getString();
         if (playerEntity instanceof AbstractClientPlayerEntity abstractClientPlayerEntity) {
            this.identifier = abstractClientPlayerEntity.getSkin().body().texturePath();
         }

         this.value = EntityUtils.getScoreboardHealth(playerEntity);
         this.vec3d = playerEntity.getEntityPos();

         for (int index = 0; index < 4; index++) {
            this.itemStacks[index] = playerEntity.getEquippedStack(TargetHudStyle.equipmentSlots[index]);
         }

         for (TargetHudStyle.TargetHudStyleEntry targetHudStyleEntry : this.targetHudStyleEntryByKey.values()) {
            if (targetHudStyleEntry.count == 0L
               && targetHudStyleEntry.itemStack2.getCount() == 1
               && this.itemStacks[targetHudStyleEntry.mainHandStack].isOf(targetHudStyleEntry.itemStack2.getItem())
               && (targetHudStyleEntry.mainHandStack == 4 ? playerEntity.getMainHandStack() : playerEntity.getOffHandStack()).isEmpty()) {
               targetHudStyleEntry.count = time4;
            }
         }

         this.itemStacks[4] = playerEntity.getMainHandStack();
         this.itemStacks[5] = playerEntity.getOffHandStack();
         if (playerEntity.isUsingItem() && !playerEntity.getActiveItem().isEmpty()) {
            if (playerEntity.getItemUseTimeLeft() <= 1 && !this.flag2) {
               this.flag2 = true;
               this.markStackUsed(playerEntity.getActiveItem().copyWithCount(1), time4);
            }
         } else {
            this.flag2 = false;
         }

         for (int index2 = 4; index2 < 6; index2++) {
            if (TargetHudStyle.cooldownTicks(this.itemStacks[index2]) > 0 || TargetHudStyle.isOf2(this.itemStacks[index2])) {
               this.onItemUsed(minecraftClient, playerEntity, this.itemStacks[index2], index2, time4);
            }
         }

         this.targetHudStyleEntryByKey
            .values()
            .removeIf(value2 -> value2.count != 0L && time4 - value2.count > 10000L && value2.remainingTicks(time4) <= 0);
      }

      TargetHudStyleEntry2(UUID uUID) {
         Arrays.fill(this.itemStacks, ItemStack.EMPTY);
      }

      private void onItemUsed(MinecraftClient minecraftClient, PlayerEntity playerEntity, ItemStack itemStack, int count4, long time4) {
         TargetHudStyle.TargetHudStyleEntry remove2 = this.targetHudStyleEntryByKey.remove(itemStack.getItem());
         if (remove2 != null) {
            if (itemStack.getCount() < remove2.itemStack2.getCount()
               && TargetHudStyle.getOrDefault2(itemStack) > 0
               && minecraftClient.world
                  .getEntitiesByClass(
                     ItemEntity.class, playerEntity.getBoundingBox().expand(2.0), itemEntity -> itemEntity.getStack().isOf(itemStack.getItem())
                  )
                  .isEmpty()) {
               remove2.time3 = time4;
            }

            remove2.itemStack2.setCount(itemStack.getCount());
            remove2.mainHandStack = count4;
            remove2.count = 0L;
            this.targetHudStyleEntryByKey.put(itemStack.getItem(), remove2);
         } else {
            if (this.targetHudStyleEntryByKey.size() >= 9) {
               for (Item item : new ArrayList<>(this.targetHudStyleEntryByKey.keySet())) {
                  if (TargetHudStyle.cooldownTicks(this.targetHudStyleEntryByKey.get(item).itemStack2) < TargetHudStyle.cooldownTicks(itemStack)) {
                     this.targetHudStyleEntryByKey.remove(item);
                     break;
                  }
               }

               if (this.targetHudStyleEntryByKey.size() >= 9) {
                  return;
               }
            }

            this.targetHudStyleEntryByKey.put(itemStack.getItem(), new TargetHudStyle.TargetHudStyleEntry(itemStack, count4));
         }
      }

      void markItemUsed(Item item, long time4) {
         this.markStackUsed(new ItemStack(item), time4);
      }

      void markStackUsed(ItemStack itemStack, long time4) {
         if (TargetHudStyle.hasPositiveEffect(itemStack) && TargetHudStyle.cooldownTicks(itemStack) <= 0
            || itemStack.isOf(Items.ENCHANTED_GOLDEN_APPLE)
            || itemStack.isOf(Items.GOLDEN_APPLE)
            || itemStack.isOf(Items.GOLDEN_CARROT)
            || TargetHudStyle.cooldownTicks(itemStack) > 0
               && !itemStack.isOf(Items.POTION)
               && !itemStack.isOf(Items.SPLASH_POTION)
               && !itemStack.isOf(Items.LINGERING_POTION)) {
            TargetHudStyle.TargetHudStyleEntry remove2 = this.targetHudStyleEntryByKey.remove(itemStack.getItem());
            if (remove2 == null) {
               remove2 = new TargetHudStyle.TargetHudStyleEntry(itemStack, 4);
            } else if (TargetHudStyle.isOf2(remove2.itemStack2) && remove2.itemStack2.getCount() > 1) {
               remove2.itemStack2.setCount(remove2.itemStack2.getCount() - 1);
            }

            remove2.time3 = time4;
            remove2.count = time4;
            if (this.targetHudStyleEntryByKey.size() >= 9) {
               this.targetHudStyleEntryByKey.remove(this.targetHudStyleEntryByKey.keySet().iterator().next());
            }

            this.targetHudStyleEntryByKey.put(itemStack.getItem(), remove2);
         }
      }
   }
}
