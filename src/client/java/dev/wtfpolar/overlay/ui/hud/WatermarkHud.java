package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ThemeColors;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Animation;

import dev.wtfpolar.mixin.overlay.BossBarHudMixin;
import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.module.render.InterfaceModule;
import dev.wtfpolar.overlay.render.Render2D;

import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.MinecraftClient;

public final class WatermarkHud {
   private static final float PAD = 5.5F;
   private static final float GAP = PAD * 2.0F + 3.0F;
   private static final DateTimeFormatter dateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm");
   private static final List<WatermarkHud.WatermarkEntry> value2 = new ArrayList<>(
      List.of(
         new WatermarkHud.WatermarkEntry("logo", null),
         new WatermarkHud.WatermarkEntry("avatar", "Аватарка"),
         new WatermarkHud.WatermarkEntry("user", "Логин"),
         new WatermarkHud.WatermarkEntry("fps", "ФПС"),
         new WatermarkHud.WatermarkEntry("ping", "Пинг"),
         new WatermarkHud.WatermarkEntry("coords", "Координаты"),
         new WatermarkHud.WatermarkEntry("time", "Время")
      )
   );
   private static final Animation animation = new Animation();
   private static final Animation animation2 = new Animation();
   private static final Animation animation3 = new Animation();
   private static float value3;
   private static float value4;
   private static float value5;
   private static float max2;
   private static WatermarkHud.WatermarkEntry watermarkEntry;
   private static float floatValue2;

   public static boolean mouseClicked(double amount, double amount2, int count) {
      if (count == 0 && HudRenderContext.isFlag()) {
         float[] floatArray = HudManager.toHudCoords(amount, amount2);
         WatermarkHud.WatermarkEntry watermarkEntry2 = entryAt(floatArray[0], floatArray[1]);
         if (watermarkEntry2 == null) {
            return false;
         }

         watermarkEntry = watermarkEntry2;
         floatValue2 = floatArray[0] - watermarkEntry2.animation5.floatValue();
         if (watermarkEntry2.text.equals("logo")) {
            watermarkEntry2.currentTimeMillis2 = System.currentTimeMillis();
         }

         return true;
      } else {
         return false;
      }
   }

   public static void renderWatermark(MinecraftClient minecraftClient, float value7, float value8) {
      animation.update();
      animation.animateTo(1.0, 0.3, Easings.EASE_OUT_QUART);
      animation2.update();
      animation2.animateTo(minecraftClient.getCurrentFps(), 0.15, Easings.EASE_OUT_QUART);
      String name = minecraftClient.getSession() == null ? "Apple" : minecraftClient.getSession().getUsername();
      boolean flag3 = InterfaceModule.getInstance2().isCentered() && HudManager.getValue7() > 0.0F;
      if (watermarkEntry == null) {
         String text5 = "," + InterfaceModule.getInstance2().textSetting.getValue() + ",";
         value2.sort(
            Comparator.comparingInt(
               it -> text5.contains("," + it.text + ",")
                  ? text5.indexOf("," + it.text + ",")
                  : Integer.MAX_VALUE
            )
         );
      }

      int text5 = minecraftClient.player != null
            && minecraftClient.getNetworkHandler() != null
            && minecraftClient.getNetworkHandler().getPlayerListEntry(minecraftClient.player.getUuid()) != null
         ? minecraftClient.getNetworkHandler().getPlayerListEntry(minecraftClient.player.getUuid()).getLatency()
         : 0;

      for (WatermarkHud.WatermarkEntry watermarkEntry2 : value2) {
         watermarkEntry2.flag = watermarkEntry2.text2 == null || InterfaceModule.getInstance2().watermarkComponents.matchesOption(watermarkEntry2.text2);
         switch (watermarkEntry2.text) {
            case "logo":
               watermarkEntry2.setInfo(null, null, 10.0F);
               break;
            case "avatar":
               watermarkEntry2.setInfo(null, null, 12.0F);
               break;
            case "user":
               watermarkEntry2.setInfo(name, null, 7.0F);
               break;
            case "fps":
               watermarkEntry2.setInfo(String.valueOf((int)animation2.floatValue()), "FPS", 7.0F);
               break;
            case "ping":
               watermarkEntry2.setInfo(String.valueOf(text5), "ms", 7.0F);
               break;
            case "coords":
               watermarkEntry2.setInfo(
                  minecraftClient.player == null
                     ? "0 0 0"
                     : minecraftClient.player.getBlockX() + " " + minecraftClient.player.getBlockY() + " " + minecraftClient.player.getBlockZ(),
                  null,
                  7.0F
               );
               break;
            case "time":
               watermarkEntry2.setInfo(LocalTime.now().format(dateTimeFormatter), null, 7.0F);
         }

         watermarkEntry2.animation6.update();
         watermarkEntry2.animation6
            .animateTo(
               watermarkEntry2.text.equals("fps")
                  ? progressBetween(animation2.floatValue(), 60.0F, 25.0F)
                  : (watermarkEntry2.text.equals("ping") ? progressBetween(text5, 120.0F, 300.0F) : 0.0),
               0.5,
               Easings.EASE_OUT_QUART
            );
         watermarkEntry2.animation4.update();
         watermarkEntry2.animation4.animateTo(watermarkEntry2.infoWidth(), 0.05, Easings.EASE_OUT_EXPO);
      }

      float value9 = 0.0F;

      for (WatermarkHud.WatermarkEntry watermarkEntry3 : value2) {
         if (!(watermarkEntry3.round2() < 1.0F)) {
            if (value9 > 0.0F) {
               value9 += GAP;
            }

            value9 += watermarkEntry3.round2();
         }
      }

      max2 = Math.max(value9 + PAD * 2.0F, 1.0F);
      float watermarkEntry2 = GuiScale.windowScale() / GuiScale.baseScale();
      if (flag3) {
         value7 = HudManager.getValue7() / 2.0F - max2 / 2.0F;
         value8 = 5.0F;
      } else {
         float[] floatArray = HudManager.getPosition("watermark", value7, value8);
         value7 = floatArray[0];
         value8 = floatArray[1];
      }

      int watermarkEntry3 = minecraftClient.inGameHud != null ? ((BossBarHudMixin)minecraftClient.inGameHud.getBossBarHud()).getEvents().size() : 0;
      float targetValue = 0.0F;
      if (watermarkEntry3 > 0) {
         float value10 = (12.0F + (watermarkEntry3 - 1) * 19.0F + 8.0F + 1.5F) * watermarkEntry2;
         float value11 = HudManager.getValue7() / 2.0F;
         if (value7 < value11 + 91.0F * watermarkEntry2 && value7 + max2 > value11 - 91.0F * watermarkEntry2 && value8 < value10) {
            targetValue = value10 - value8;
         }
      }

      animation3.update();
      animation3.animateTo(targetValue, 0.2, Easings.EASE_OUT_QUAD);
      value8 += animation3.floatValue();
      value4 = value7;
      value5 = value8;
      HudManager.register("watermark", value7, value8, max2, 15.0F);
      value3 = HudManager.getValue8() > 0.0F ? (value8 + 15.0F) / HudManager.getValue8() : 0.0F;
      float value10 = animation.floatValue();
      if (!(value10 <= 0.001F)) {
         boolean value11 = HudRenderContext.isFlag();
         float scaledX = (float)(minecraftClient.mouse.getScaledX(minecraftClient.getWindow()) * watermarkEntry2);
         float scaledY = (float)(minecraftClient.mouse.getScaledY(minecraftClient.getWindow()) * watermarkEntry2);
         if (watermarkEntry != null) {
            removeEntry(scaledX);
         }

         float value12 = value7 + PAD;

         for (WatermarkHud.WatermarkEntry watermarkEntry4 : value2) {
            watermarkEntry4.animation5.update();
            float value = watermarkEntry4 == watermarkEntry
               ? Math.max(value7 + PAD, Math.min(scaledX - floatValue2, value7 + max2 - PAD - watermarkEntry4.round2()))
               : value12;
            if (!watermarkEntry4.flag2) {
               watermarkEntry4.flag2 = true;
               watermarkEntry4.animation5.resetTo(value);
            } else if (watermarkEntry4 == watermarkEntry) {
               watermarkEntry4.animation5.resetTo(value);
            } else {
               watermarkEntry4.animation5.animateTo(value, 0.15, Easings.EASE_OUT_EXPO);
            }

            if (watermarkEntry4.round2() >= 1.0F) {
               value12 += watermarkEntry4.round2() + GAP;
            }
         }

         float value13 = Float.MAX_VALUE;
         float watermarkEntry4 = -Float.MAX_VALUE;

         for (WatermarkHud.WatermarkEntry watermarkEntry5 : value2) {
            if (!(watermarkEntry5.round2() < 1.0F)) {
               value13 = Math.min(value13, watermarkEntry5.animation5.floatValue());
               watermarkEntry4 = Math.max(watermarkEntry4, watermarkEntry5.animation5.floatValue() + watermarkEntry5.round2());
            }
         }

         float value14 = value13 == Float.MAX_VALUE ? value7 : value13 - 4.0F;
         float watermarkEntry5 = value13 == Float.MAX_VALUE ? max2 : watermarkEntry4 - value13 + 8.0F;
         WatermarkHud.WatermarkEntry watermarkEntry6 = value11 ? (watermarkEntry != null ? watermarkEntry : entryAt(scaledX, scaledY)) : null;
         float value15 = value8 + 7.5F;

         for (WatermarkHud.WatermarkEntry watermarkEntry7 : value2) {
            watermarkEntry7.animation7.update();
            watermarkEntry7.animation7.animateTo(watermarkEntry7 == watermarkEntry6 ? 1.0 : 0.0, 0.2, Easings.EASE_OUT_QUART);
            if (watermarkEntry7 != watermarkEntry && watermarkEntry7.flag && watermarkEntry7.round2() >= 1.0F) {
               watermarkEntry7.renderInfo(value8, value15, value10);
            }
         }

         if (watermarkEntry != null && watermarkEntry.flag && watermarkEntry.round2() >= 1.0F) {
            watermarkEntry.renderInfo(value8, value15, value10);
         }
      }
   }

   private static int warnColor(int count, float value7) {
      int count2 = UiTheme.lerpColor(count, -42406, value7);
      return UiTheme.lerpColor(count2, -55256, ThemeColors.max2((value7 - 0.7F) / 0.3F));
   }

   public static float getValue3() {
      return value3;
   }

   private static WatermarkHud.WatermarkEntry entryAt(float value7, float value8) {
      if (!(value8 < value5 + 3.5F) && !(value8 > value5 + 15.0F - 3.5F)) {
         for (WatermarkHud.WatermarkEntry watermarkEntry2 : value2) {
            float value9 = watermarkEntry2.round2();
            float value10 = Math.min(value9 * 0.25F, 3.0F);
            if (value9 >= 1.0F
               && value7 >= watermarkEntry2.animation5.floatValue() + value10
               && value7 <= watermarkEntry2.animation5.floatValue() + value9 - value10) {
               return watermarkEntry2;
            }
         }

         return null;
      } else {
         return null;
      }
   }

   public static void copyHovered() {
      if (watermarkEntry != null) {
         watermarkEntry = null;
         StringBuilder stringBuilder = new StringBuilder();

         for (WatermarkHud.WatermarkEntry watermarkEntry2 : value2) {
            stringBuilder.append(stringBuilder.isEmpty() ? "" : ",").append(watermarkEntry2.text);
         }

         InterfaceModule.getInstance2().textSetting.setValue(stringBuilder.toString());
      }
   }

   private static float progressBetween(float value7, float value8, float value9) {
      return value9 > value8
         ? ThemeColors.max2((value7 - value8) / (value9 - value8))
         : ThemeColors.max2((value8 - value7) / (value8 - value9));
   }

   private static void removeEntry(float value7) {
      float value8 = value7 - floatValue2 + watermarkEntry.round2() / 2.0F;
      value2.remove(watermarkEntry);
      float value9 = value4 + PAD;
      int count = 0;

      for (int index = 0; index < value2.size(); index++) {
         float value10 = value2.get(index).round2();
         if (!(value10 < 1.0F)) {
            if (value8 > value9 + value10 / 2.0F) {
               count = index + 1;
            }

            value9 += value10 + GAP;
         }
      }

      value2.add(count, watermarkEntry);
   }

   private static final class WatermarkEntry {
      final String text;
      final String text2;
      boolean flag = true;
      final Animation animation4 = new Animation();
      final Animation animation5 = new Animation();
      final Animation animation6 = new Animation();
      final Animation animation7 = new Animation();
      boolean flag2;
      long currentTimeMillis2;
      String text3;
      String text4;
      float value6;

      void setInfo(String text5, String text6, float value7) {
         this.text3 = text5;
         this.text4 = text6;
         this.value6 = value7;
      }

      WatermarkEntry(String text5, String text6) {
         this.text = text5;
         this.text2 = text6;
      }

      float round2() {
         return Math.round(this.animation4.floatValue());
      }

      void renderInfo(float value7, float value8, float value9) {
         float value10 = Math.round((this.animation5.floatValue() + this.pulseOffset()) * 2.0F) / 2.0F;
         float value11 = this.animation7.floatValue();
         float chipX = value10 - WatermarkHud.PAD;
         float chipW = this.round2() + WatermarkHud.PAD * 2.0F;
         HudStyle.drawPanelBlur(chipX, value7, chipW, 15.0F, value9, 5.5F, dev.wtfpolar.overlay.render.ShapeDrawing.ShapeDrawingEntry.MIDDLE);
         if (value11 > 0.001F) {
            Render2D.drawRect2(chipX + 1.0F, value7 + 1.0F, chipW - 2.0F, 13.0F, 4.75F, UiTheme.withAlpha(-1, value11 * 0.10F * value9));
         }
         if (!this.text.equals("logo") && !this.text.equals("avatar")) {
            Render2D.drawRect2(value10 - 1.5F, value8 - this.value6 / 2.0F - 1.5F, this.value6 + 3.0F, this.value6 + 3.0F, 2.75F,
                    UiTheme.withAlpha(ThemeColors.count4, 0.22F * value9));
         }

         float value12 = this.animation6.floatValue();
         int count = UiTheme.withAlpha(WatermarkHud.warnColor(ThemeColors.count4, value12), value9);
         int count2 = UiTheme.withAlpha(WatermarkHud.warnColor(HudStyle.textColor(1.0F), value12), value9);
         float value13 = value8 - this.value6 / 2.0F;
         switch (this.text) {
            case "logo":
               Render2D.drawImage8("assets/client/textures/applehud/apple.png", value10, value13, this.value6, this.value6, 0.0F, count);
               break;
            case "avatar":
               Render2D.drawImage8(
                  "assets/apple/textures/images/avatar.png",
                  value10,
                  value13,
                  this.value6,
                  this.value6,
                  this.value6 / 2.0F,
                  UiTheme.withAlpha(-1, value9)
               );
               break;
            case "user":
               HudIcons.USER.drawIcon(value10, value13, this.value6, count);
               break;
            case "fps":
               HudIcons.FPS.drawIcon(value10, value13, this.value6, count);
               break;
            case "ping":
               HudIcons.PING.drawIcon(value10, value13, this.value6, count);
               break;
            case "coords":
               HudIcons.COORDS.drawIcon(value10, value13, this.value6, count);
               break;
            default:
               HudIcons.TIME.drawIcon(value10, value13, this.value6, count);
         }

         if (this.text3 != null && !this.text3.isEmpty()) {
            float value14 = Math.round((value10 + this.value6 + 4.0F) * 2.0F) / 2.0F;
            FontText.drawText(FontFace.SEMI_BOLD, this.text3, value14, value8 - 3.5F, 6.0F, count2);
            if (this.text4 != null && !this.text4.isEmpty()) {
               float value15 = Math.round((value14 + FontText.textWidth(FontFace.SEMI_BOLD, this.text3, 6.0F) + 2.0F) * 2.0F)
                  / 2.0F;
               FontText.drawText(FontFace.SEMI, this.text4, value15, value8 - 2.6F, 5.0F, UiTheme.withAlpha(count2, 0.55F));
            }
         }
      }

      float pulseOffset() {
         if (this.currentTimeMillis2 == 0L) {
            return 0.0F;
         } else {
            long currentTimeMillis3 = System.currentTimeMillis() - this.currentTimeMillis2;
            if (currentTimeMillis3 >= 360L) {
               this.currentTimeMillis2 = 0L;
               return 0.0F;
            } else {
               return (float)Math.sin((float)currentTimeMillis3 / 1000.0F * 70.0F) * 2.5F * (1.0F - (float)currentTimeMillis3 / 360.0F);
            }
         }
      }

      float infoWidth() {
         if (!this.flag) {
            return 0.0F;
         }

         if (this.text3 != null && !this.text3.isEmpty()) {
            float value7 = this.value6 + 4.0F + FontText.textWidth(FontFace.SEMI_BOLD, this.text3, 6.0F);
            if (this.text4 != null && !this.text4.isEmpty()) {
               value7 += 2.0F + FontText.textWidth(FontFace.SEMI, this.text4, 5.0F);
            }

            return value7;
         } else {
            return this.value6;
         }
      }
   }
}
