package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.ui.AnimatedValue;
import dev.wtfpolar.overlay.ui.setting.SettingRenderContext;
import dev.wtfpolar.overlay.ui.setting.SettingRendererRegistry;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.module.render.InterfaceModule;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.Setting;

import java.util.ArrayList;

public final class HudElementTypes {
   private static final AnimatedValue animatedValue = new AnimatedValue(180L);
   private static final SettingRenderContext settingRenderContext = new SettingRenderContext();
   private static String text;
   private static boolean flag;
   private static float max2;
   private static float max3;
   private static float value = 60.0F;
   private static boolean flag2;
   private static float value2;
   private static float value3;
   private static String text2;
   private static float value4;
   private static float value5;

   public static boolean mouseClicked(double amount, double amount2, int count) {
      float[] floatArray = HudManager.toHudCoords(amount, amount2);
      float value6 = floatArray[0];
      float value7 = floatArray[1];
      boolean flag3 = text != null
         && flag
         && value6 >= max2
         && value6 <= max2 + 103.3F
         && value7 >= max3
         && value7 <= max3 + value;
      if (count == 1) {
         if (flag3) {
            for (int index = settingRenderContext.settingRenderContextEntry2s.size() - 1; index >= 0; index--) {
               SettingRenderContext.SettingRenderContextEntry2 settingRenderContextEntry2 = settingRenderContext.settingRenderContextEntry2s.get(index);
               if (settingRenderContextEntry2.rightAction() != null
                  && UiTheme.isHovered(value6, value7, settingRenderContextEntry2.x(), settingRenderContextEntry2.y(), settingRenderContextEntry2.w(), settingRenderContextEntry2.h())) {
                  settingRenderContextEntry2.rightAction().run();
                  return true;
               }
            }

            resetPopup();
            return true;
         } else {
            String text3 = HudManager.elementAtForSettings(value6, value7);
            if (text3 != null && !settingsFor(text3).isEmpty()) {
               openPopup(text3, value6, value7);
               return true;
            } else if (text != null && flag) {
               resetPopup();
               return true;
            } else {
               return false;
            }
         }
      } else if (count == 0 && text != null && flag) {
         if (settingRenderContext.object != null) {
            for (int index2 = settingRenderContext.settingRenderContextEntry2s.size() - 1; index2 >= 0; index2--) {
               SettingRenderContext.SettingRenderContextEntry2 settingRenderContextEntry2 = settingRenderContext.settingRenderContextEntry2s.get(index2);
               if (UiTheme.isHovered(value6, value7, settingRenderContextEntry2.x(), settingRenderContextEntry2.y(), settingRenderContextEntry2.w(), settingRenderContextEntry2.h())) {
                  settingRenderContextEntry2.action().run();
                  return true;
               }
            }

            return true;
         } else {
            if (!flag3) {
               resetPopup();
               return false;
            }

            for (int index3 = settingRenderContext.settingRenderContextEntry2s.size() - 1; index3 >= 0; index3--) {
               SettingRenderContext.SettingRenderContextEntry2 settingRenderContextEntry2 = settingRenderContext.settingRenderContextEntry2s.get(index3);
               if (UiTheme.isHovered(value6, value7, settingRenderContextEntry2.x(), settingRenderContextEntry2.y(), settingRenderContextEntry2.w(), settingRenderContextEntry2.h())) {
                  settingRenderContextEntry2.action().run();
                  return true;
               }
            }

            flag2 = true;
            value2 = value6 - max2;
            value3 = value7 - max3;
            return true;
         }
      } else {
         return false;
      }
   }

   static void renderSettingsPopup(float mouseX, float mouseY, boolean flag3) {
      animatedValue.setTarget(flag && flag3 && text != null ? 1.0 : 0.0);
      float value6 = (float)animatedValue.get();
      if (text != null && !(value6 < 0.01F)) {
         if (flag2) {
            max2 = Math.max(5.0F, Math.min(Math.max(5.0F, HudManager.getValue7() - 103.3F - 5.0F), mouseX - value2));
            max3 = Math.max(5.0F, Math.min(Math.max(5.0F, HudManager.getValue8() - value - 5.0F), mouseY - value3));
         }

         ArrayList<Setting<?>> value7 = settingsFor(text);
         float value8 = 0.0F;

         for (int index = 0; index < value7.size(); index++) {
            value8 += SettingRendererRegistry.measure(settingRenderContext, value7.get(index), 90.8F)
               + (index < value7.size() - 1 ? 3.5F : 0.0F);
         }

         float value9 = 5.1F + value8 + 5.1F;
         value = value9;
         settingRenderContext.begin(HudRenderContext.getDrawContext2(), 1.0F, mouseX, mouseY);
         HudRenderContext.pushUniformScale(max2 + 51.65F, max3 + value9 / 2.0F, 0.96F + 0.04F * value6);
         HudStyle.drawPanelBlur(max2, max3, 103.3F, value9, value6, 4.5F, ShapeDrawing.ShapeDrawingEntry.LOW);
         Render2D.pushAlpha(value6);
         float value10 = max3 + 5.1F;

         for (Setting<?> value11 : value7) {
            value10 += SettingRendererRegistry.render2(settingRenderContext, value11, 1.0F, max2 + 6.3F, value10, 90.8F, null) + 3.5F;
         }

         settingRenderContext.flushOverlays();
         Render2D.popAlpha();
         HudRenderContext.popMatrix2();
      } else {
         if (!flag) {
            text = null;
            if (text2 != null && flag3) {
               openPopupNow(text2, value4, value5);
            }
         }
      }
   }

   public static void resetPopup() {
      flag = false;
      flag2 = false;
      text2 = null;
      settingRenderContext.object = null;
   }

   private HudElementTypes() {
   }

   public static void openPopup(String text3, float value6, float value7) {
      if (text != null && flag && animatedValue.get() > 0.05) {
         text2 = text3;
         value4 = value6;
         value5 = value7;
         flag = false;
      } else {
         openPopupNow(text3, value6, value7);
      }
   }

   private static void openPopupNow(String text3, float value6, float value7) {
      text2 = null;
      text = text3;
      flag = true;
      settingRenderContext.object = null;
      max2 = Math.max(5.0F, Math.min(Math.max(5.0F, HudManager.getValue7() - 103.3F - 5.0F), value6 + 2.0F));
      max3 = Math.max(5.0F, Math.min(Math.max(5.0F, HudManager.getValue8() - value - 5.0F), value7 + 2.0F));
   }

   private static ArrayList<Setting<?>> settingsFor(String text3) {
      ArrayList<Setting<?>> arrayList = new ArrayList<>();
      if ("watermark".equals(text3)) {
         arrayList.add(InterfaceModule.getInstance2().centered);
         arrayList.add(InterfaceModule.getInstance2().watermarkComponents);
      }

      if ("potions".equals(text3)) {
         arrayList.add(InterfaceModule.getInstance2().showDonatePotions);
      }

      if ("target".equals(text3)) {
         arrayList.add(InterfaceModule.getInstance2().hitParticles);
      }

      return arrayList;
   }

   public static void endFrame() {
      flag2 = false;
   }

   public static boolean isPopupOpen() {
      return text != null && animatedValue.get() > 0.01;
   }
}
