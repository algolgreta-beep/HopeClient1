package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.CornerRadii;
import dev.wtfpolar.overlay.util.EntityUtils;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.util.GlintMode;
import dev.wtfpolar.overlay.render.ItemRenderCache;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.render.ThemeColors;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.overlay.module.combat.AttackAuraModule;
import dev.wtfpolar.overlay.util.Colors;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.module.render.InterfaceModule;
import dev.wtfpolar.overlay.util.ItemDrawOptions;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.module.player.ServerHelperModule;
import dev.wtfpolar.overlay.module.misc.YTMODEModule;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.EquipmentSlot;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.resource.Resource;
import net.minecraft.resource.ResourceManager;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;

public final class TargetHud {
   private static final Animation animation = new Animation();
   private static final Animation animation2 = new Animation();
   private static final Animation animation3 = new Animation();
   private static final Animation animation4 = new Animation();
   private static final Animation animation5 = new Animation();
   private static final Map<EntityType<?>, Identifier> valueByKey = new HashMap<>();
   private static final Map<Identifier, float[]> valueByKey2 = new HashMap<>();
   private static final ArrayList<TargetHud.TargetEntry> targetEntrys = new ArrayList<>();
   private static LivingEntity livingEntity3;
   private static LivingEntity livingEntity4;
   private static LivingEntity livingEntity5;
   private static long time;
   private static int count;

   private static int readInt(byte[] byteArray, int count2) {
      return (byteArray[count2] & 0xFF) << 24
         | (byteArray[count2 + 1] & 0xFF) << 16
         | (byteArray[count2 + 2] & 0xFF) << 8
         | byteArray[count2 + 3] & 0xFF;
   }

   private static boolean isPngHeader(byte[] byteArray) {
      return byteArray.length == 24
         && (byteArray[0] & 255) == 137
         && byteArray[1] == 80
         && byteArray[2] == 78
         && byteArray[3] == 71
         && byteArray[12] == 73
         && byteArray[13] == 72
         && byteArray[14] == 68
         && byteArray[15] == 82;
   }

   private static float snapHalf(float value) {
      return Math.round(value * 2.0F) / 2.0F;
   }

   public static void renderTarget(MinecraftClient minecraftClient, float value, float value2, float value3) {
      long currentTimeMillis2 = System.currentTimeMillis();
      LivingEntity livingEntity = findTarget(minecraftClient);
      if (livingEntity != null) {
         livingEntity3 = livingEntity;
         time = currentTimeMillis2;
      }

      boolean alive = livingEntity3 == null || !livingEntity3.isAlive() || livingEntity3.isRemoved() || currentTimeMillis2 - time > 800L;
      animation.update();
      animation.animateTo(alive ? 0.0 : 1.0, 0.18, Easings.EASE_OUT_QUART);
      float value4 = animation.floatValue();
      if (!(value4 <= 0.01F) && livingEntity3 != null) {
         if (livingEntity3 != livingEntity4) {
            livingEntity5 = livingEntity4;
            livingEntity4 = livingEntity3;
            animation5.resetTo(0.0);
            animation5.animateTo(1.0, 0.32, Easings.EASE_OUT_EXPO);
         }

         animation5.update();
         float value5 = YTMODEModule.getInstance().isEnabled() && livingEntity3.isInvisible()
            ? 1000.0F
            : (livingEntity3 instanceof PlayerEntity ? EntityUtils.getScoreboardHealth(livingEntity3) : livingEntity3.getHealth());
         float value6 = Math.max(1.0F, Math.max(livingEntity3.getMaxHealth(), value5));
         float value7 = MathHelper.clamp(value5, 0.0F, value6);
         float value8 = MathHelper.clamp(livingEntity3.getAbsorptionAmount(), 0.0F, value6);
         boolean flag = value8 > 0.01F;
         float targetValue = value7 / value6;
         float targetValue2 = flag ? value8 / value6 : 0.0F;
         animation2.update();
         animation2.animateTo(targetValue, 0.5, Easings.EASE_OUT_EXPO);
         if (flag) {
            animation3.update();
            animation3.animateTo(targetValue2, 0.5, Easings.EASE_OUT_EXPO);
         } else {
            animation3.resetTo(0.0);
         }

         float[] floatArray = HudManager.getPosition("target", value / 2.0F - 56.0F, value2 / 2.0F + 24.0F);
         HudManager.register("target", floatArray[0], floatArray[1], 112.0F, 34.0F);
         HudRenderContext.pushTranslate(floatArray[0] + 56.0F, floatArray[1] + 17.0F, value4);
         float value9 = floatArray[0];
         float value10 = floatArray[1];
         float value11 = 1.0F - (float)Easings.EASE_OUT_EXPO.apply(value4);
         HudStyle.drawPanelMiddle(value9, value10, 112.0F, 34.0F, value4, 8.0F);
         float value12 = animation5.floatValue();
         float value13 = value9 + 4.0F - value11 * 16.0F;
         float value14 = value10 + 4.0F;
         float hurt = MathHelper.clamp(livingEntity3.hurtTime / 10.0F, 0.0F, 1.0F);
         Render2D.drawRect2(snapHalf(value13) - 1.25F, snapHalf(value14) - 1.25F, 28.5F, 28.5F, 5.5F,
            UiTheme.withAlpha(UiTheme.lerpColor(ThemeColors.count4, 0xFFFF4D4D, hurt), value4 * 0.45F));
         if (livingEntity5 != null && value12 < 0.999F) {
            drawHead(minecraftClient, livingEntity5, value13 - 5.0F * value12, value14, 26.0F, value4 * (1.0F - value12));
         }

         drawHead(
            minecraftClient, livingEntity3, value13 + 5.0F * (1.0F - value12), value14, 26.0F, value4 * (livingEntity5 != null ? value12 : 1.0F)
         );
         if (InterfaceModule.getInstance2().hitParticles.isChecked() && livingEntity3.hurtTime > count) {
            fadeOutParticles(value13 + 13.0F, value14 + 13.0F, currentTimeMillis2);
         }

         count = livingEntity3.hurtTime;
         animation4.update();
         animation4.animateTo(hasHeldItems(livingEntity3) ? 1.0 : 0.0, 0.35, Easings.EASE_OUT_QUAD);
         float value15 = value10 + 7.5F - value11 * 6.0F;
         float value16 = value10 + 23.0F + value11 * 6.0F;
         float value17 = value9 + 35.0F;
         float value18 = value9 + 107.0F;
         float value19 = value18 - value17;
         String text = formatHealth(value7);
         float hpWidth = FontText.textWidth(FontFace.SEMI_BOLD, text, 8.0F);
         float value21 = value19;
         drawName(livingEntity3, value17, value15, Math.max(10.0F, value19 - hpWidth - 4.0F), value4);
         float value22 = animation4.floatValue();
         if (value22 > 0.01F) {
            drawHealthBar(
               livingEntity3,
               value9 + 4.0F,
               value10 - 10.0F + (1.0F - value22) * 4.0F - value11 * 6.0F,
               value18 - value9 - 4.0F,
               value4 * value22
            );
         }

         drawBackground(value17, value16, value21, value4);
         FontText.drawText(
            FontFace.SEMI_BOLD,
            text,
            value18 - hpWidth,
            value10 + 5.5F - value11 * 6.0F,
            8.0F,
            UiTheme.withAlpha(healthColor(animation2.floatValue()), value4)
         );
         pruneParticles(currentTimeMillis2, value4);
         HudRenderContext.popMatrix2();
      } else {
         if (alive && value4 <= 0.01F) {
            livingEntity3 = null;
         }

         livingEntity4 = null;
         livingEntity5 = null;
         animation5.resetTo(1.0);
      }
   }

   private static int healthColor(float fraction) {
      float f = MathHelper.clamp(fraction, 0.0F, 1.0F);
      return f < 0.5F
         ? UiTheme.lerpColor(0xFFFF4D4D, 0xFFFFC94D, f * 2.0F)
         : UiTheme.lerpColor(0xFFFFC94D, 0xFF5BE38A, (f - 0.5F) * 2.0F);
   }

   private static void drawBackground(float value, float value2, float value3, float value4) {
      CornerRadii cornerRadii = CornerRadii.uniform(2.5F);
      int count42 = healthColor(animation2.floatValue());
      int count2 = Colors.lerpArgb(count42, -16777216, 0.35F);
      float value5 = value4 * 0.15F;
      int count3 = Colors.scaleAlpha(count42, value5);
      int count5 = Colors.scaleAlpha(count2, value5);
      ShapeDrawing.drawGradientShape(value, value2, value3, 5.0F, count3, count3, count5, count5, 1.0F, cornerRadii);
      int count6 = Colors.scaleAlpha(count42, value4);
      int count7 = Colors.scaleAlpha(count2, value4);
      float value6 = value3 * MathHelper.clamp(animation2.floatValue(), 0.0F, 1.0F);
      if (value6 > 0.5F) {
         ShapeDrawing.drawGradientShape(value, value2, value6, 5.0F, count6, count6, count7, count7, 1.0F, cornerRadii);
      }

      if (!ServerHelperModule.getInstance2().modeSetting.isSelected("FunTime")) {
         float value7 = value4 * 0.9F;
         int count8 = Colors.scaleAlpha(-7717102, value7);
         int count9 = Colors.scaleAlpha(-1013958, value7);
         float value8 = Math.min(value3, value3 * MathHelper.clamp(animation3.floatValue(), 0.0F, 1.0F));
         if (value8 > 0.5F) {
            ShapeDrawing.drawGradientShape(value, value2, value8, 5.0F, count8, count8, count9, count9, 1.0F, cornerRadii);
         }
      }
   }

   private static void drawHealthBar(LivingEntity livingEntity, float value, float value2, float value3, float value4) {
      float value5 = snapHalf(value);
      float value6 = snapHalf(value2);
      float value7 = value5 + value3;
      float value8 = value5;

      for (EquipmentSlot equipmentSlot : new EquipmentSlot[]{
         EquipmentSlot.MAINHAND, EquipmentSlot.OFFHAND, EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
      }) {
         ItemStack equippedStack = livingEntity.getEquippedStack(equipmentSlot);
         if (!equippedStack.isEmpty()) {
            if (value8 + 8.0F > value7) {
               break;
            }

            ItemRenderCache.drawItem(equippedStack, value8, value6, 8.0F, ItemDrawOptions.decorated(value4).glint(GlintMode.OFF));
            value8 += 9.0F;
         }
      }
   }

   private static Identifier getTexture2(MinecraftClient minecraftClient, LivingEntity livingEntity) {
      try {
         EntityRenderManager entityRenderDispatcher = minecraftClient.getEntityRenderDispatcher();
         if (entityRenderDispatcher.getRenderer(livingEntity) instanceof LivingEntityRenderer livingEntityRenderer
            && entityRenderDispatcher.getAndUpdateRenderState(livingEntity, 1.0F) instanceof LivingEntityRenderState livingEntityRenderState) {
            Identifier texture = livingEntityRenderer.getTexture(livingEntityRenderState);
            return texture != null && minecraftClient.getResourceManager().getResource(texture).isPresent() ? texture : null;
         }
      } catch (Throwable throwable) {
      }

      return null;
   }

   private static Identifier getSkin2(MinecraftClient minecraftClient, LivingEntity livingEntity) {
      if (livingEntity instanceof AbstractClientPlayerEntity abstractClientPlayerEntity) {
         return abstractClientPlayerEntity.getSkin().body().texturePath();
      } else {
         EntityType<?> type = livingEntity.getType();
         if (valueByKey.containsKey(type)) {
            return valueByKey.get(type);
         }

         ResourceManager resourceManager = minecraftClient.getResourceManager();
         String path = EntityType.getId(type).getPath();
         Identifier identifier = Identifier.ofVanilla("textures/entity/" + path + ".png");
         if (resourceManager.getResource(identifier).isEmpty()) {
            identifier = Identifier.ofVanilla("textures/entity/" + path + "/" + path + ".png");
         }

         if (resourceManager.getResource(identifier).isEmpty()) {
            identifier = getTexture2(minecraftClient, livingEntity);
         }

         valueByKey.put(type, identifier);
         return identifier;
      }
   }

   private static String formatHealth(float value) {
      int count2 = (int)value;
      int count3 = Math.round((value - count2) * 10.0F);
      if (count3 >= 10) {
         return Integer.toString(count2 + 1);
      } else {
         return count3 <= 0 ? Integer.toString(count2) : count2 + "." + count3;
      }
   }

   private static void drawHead(MinecraftClient minecraftClient, LivingEntity livingEntity, float value, float value2, float value3, float value4) {
      if (!(value4 <= 0.004F)) {
         float value5 = snapHalf(value);
         float value6 = snapHalf(value2);
         CornerRadii cornerRadii = CornerRadii.uniform(4.0F);
         Identifier identifier = getSkin2(minecraftClient, livingEntity);
         if (identifier == null) {
            float value7 = value3 * 0.25F;
            ShapeDrawing.drawLine(
               value5, value6, value3, value3, Colors.lerpArgb(-15790575, -1, 0.15F), value4 * 0.6F, cornerRadii
            );
            HudIcons.USER
               .drawIcon(
                  value5 + value7,
                  value6 + value7,
                  value3 * 0.5F,
                  UiTheme.withAlpha(HudStyle.accentSoft(1.0F), value4)
               );
         } else {
            float[] floatArray = faceUv(minecraftClient, identifier);
            String toString2 = identifier.toString();
            int count2 = UiTheme.withAlpha(-1, value4);
            Render2D.drawImage4(
               toString2,
               value5,
               value6,
               value3,
               value3,
               4.0F,
               0.25F,
               floatArray[0],
               floatArray[1],
               floatArray[2],
               floatArray[3],
               count2
            );
            if (floatArray[4] > 0.5F) {
               Render2D.drawImage4(
                  toString2,
                  value5,
                  value6,
                  value3,
                  value3,
                  4.0F,
                  0.25F,
                  floatArray[5],
                  floatArray[6],
                  floatArray[7],
                  floatArray[8],
                  count2
               );
            }

            float value8 = livingEntity.maxHurtTime > 0 ? (float)livingEntity.hurtTime / livingEntity.maxHurtTime : 0.0F;
            if (value8 > 0.0F) {
               ShapeDrawing.drawLine(value5, value6, value3, value3, -65536, value4 * value8 * 0.55F, cornerRadii);
            }
         }
      }
   }

   private static void drawName(LivingEntity livingEntity, float value, float value2, float value3, float value4) {
      String string = livingEntity.getName().getString();
      float value5 = value + Math.max(0.0F, value3);
      FontText.drawTextFaded(
         FontFace.SEMI_BOLD,
         string,
         value,
         value2,
         6.0F,
         UiTheme.withAlpha(HudStyle.textColor(1.0F), value4),
         value,
         value5,
         4.0F,
         false,
         true
      );
   }

   private static float[] faceUv(MinecraftClient minecraftClient, Identifier identifier) {
      float[] floatArray = valueByKey2.get(identifier);
      if (floatArray != null) {
         return floatArray;
      }

      int count2 = 64;
      int count3 = 64;
      Optional<Resource> resource = minecraftClient.getResourceManager().getResource(identifier);
      if (resource.isPresent()) {
         boolean flag = false;

         try (InputStream inputStream = resource.get().getInputStream()) {
            byte[] byteArray = inputStream.readNBytes(24);
            if (isPngHeader(byteArray)) {
               count2 = Math.max(1, readInt(byteArray, 16));
               count3 = Math.max(1, readInt(byteArray, 20));
               flag = true;
            }
         } catch (Exception exception) {
         }

         if (!flag) {
            try (
               InputStream inputStream2 = resource.get().getInputStream();
               NativeImage nativeImage = NativeImage.read(inputStream2);
            ) {
               count2 = Math.max(1, nativeImage.getWidth());
               count3 = Math.max(1, nativeImage.getHeight());
            } catch (Exception exception2) {
            }
         }
      }

      float flag = count2 == 64 && count3 == 64 ? 1.0F : 0.0F;
      float[] floatArray2 = new float[]{
         8.0F / count2,
         8.0F / count3,
         16.0F / count2,
         16.0F / count3,
         flag,
         40.0F / count2,
         8.0F / count3,
         48.0F / count2,
         16.0F / count3
      };
      valueByKey2.put(identifier, floatArray2);
      return floatArray2;
   }

   private static void fadeOutParticles(float value, float value2, long time2) {
      targetEntrys.replaceAll(
         value3 -> value3.fadeFromMs() > 0L
            ? value3
            : new TargetHud.TargetEntry(
               value3.startX(), value3.startY(), value3.offsetX(), value3.offsetY(), value3.size(), value3.bornMs(), time2
            )
      );
      ThreadLocalRandom threadLocalRandom = ThreadLocalRandom.current();
      int nextInt2 = 10 + threadLocalRandom.nextInt(4);

      for (int index = 0; index < nextInt2; index++) {
         double nextDouble2 = (Math.PI * 2) * (index + threadLocalRandom.nextDouble(0.7)) / nextInt2;
         float nextFloat2 = 20.0F + threadLocalRandom.nextFloat() * 14.0F;
         float nextFloat3 = 5.0F + threadLocalRandom.nextFloat() * 4.0F;
         targetEntrys.add(
            new TargetHud.TargetEntry(
               value, value2, (float)Math.cos(nextDouble2) * nextFloat2, (float)Math.sin(nextDouble2) * nextFloat2, nextFloat3, time2, 0L
            )
         );
      }
   }

   private TargetHud() {
   }

   private static void pruneParticles(long time2, float value) {
      targetEntrys.removeIf(
         it -> time2 - it.bornMs() >= 1000L || it.fadeFromMs() > 0L && time2 - it.fadeFromMs() >= 200L
      );
      if (!targetEntrys.isEmpty()) {
         if (HudRenderContext.getDrawContext2() != null) {
            HudRenderContext.getDrawContext2().createNewRootLayer();
         }

         for (TargetHud.TargetEntry targetEntry : targetEntrys) {
            float bornMs2 = (float)(time2 - targetEntry.bornMs()) / 1000.0F;
            float value2 = 1.0F - bornMs2;
            float value3 = 1.0F - value2 * value2 * value2;
            float value4 = Math.min(1.0F, bornMs2 / 0.15F) * value2 * value;
            float startX2 = targetEntry.startX() + targetEntry.offsetX() * value3;
            float startY2 = targetEntry.startY() + targetEntry.offsetY() * value3;
            if (targetEntry.fadeFromMs() > 0L) {
               value4 *= Math.max(0.0F, 1.0F - (float)(time2 - targetEntry.fadeFromMs()) / 200.0F);
            }

            float size2 = targetEntry.size() * (1.0F - bornMs2 * 0.4F);
            float value5 = size2 / 2.0F;
            Render2D.drawImage3(
               "assets/apple/textures/particles/glow.png",
               startX2 - value5,
               startY2 - value5,
               size2,
               0.0F,
               0.0F,
               startX2,
               startY2,
               UiTheme.withAlpha(ThemeColors.count4, value4)
            );
         }
      }
   }

   private static boolean hasHeldItems(LivingEntity livingEntity) {
      if (livingEntity.getMainHandStack().isEmpty() && livingEntity.getOffHandStack().isEmpty()) {
         for (EquipmentSlot equipmentSlot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!livingEntity.getEquippedStack(equipmentSlot).isEmpty()) {
               return true;
            }
         }

         return false;
      } else {
         return true;
      }
   }

   private static LivingEntity findTarget(MinecraftClient minecraftClient) {
      if (minecraftClient.player == null) {
         return null;
      } else if (HudRenderContext.isFlag()) {
         return minecraftClient.player;
      } else {
         AttackAuraModule attackAuraModule = AttackAuraModule.getInstance();
         if (attackAuraModule.isEnabled() && attackAuraModule.getTarget() instanceof LivingEntity livingEntity && livingEntity.isAlive()) {
            return livingEntity;
         } else {
            return minecraftClient.targetedEntity instanceof LivingEntity livingEntity2 && livingEntity2 != minecraftClient.player && livingEntity2.isAlive() ? livingEntity2 : null;
         }
      }
   }

   public static float getFloatValue() {
      return animation.floatValue();
   }

   private record TargetEntry(float startX, float startY, float offsetX, float offsetY, float size, long bornMs, long fadeFromMs) {
   }
}
