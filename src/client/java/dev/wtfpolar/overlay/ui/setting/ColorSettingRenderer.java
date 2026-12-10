package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.setting.ColorSetting;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.Setting;

import java.awt.Color;

public final class ColorSettingRenderer implements SettingRenderer {
   @Override
   public float getHeight(SettingRenderContext settingRenderContext, Setting<?> value, float value2) {
      return 7.0F * settingRenderContext.scale;
   }

   @Override
   public float render(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      ColorSetting currentColorSetting = (ColorSetting)value;
      float value6 = settingRenderContext.scale;
      settingRenderContext.drawLabel(
         currentColorSetting.name,
         value3,
         value4,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb13, ClickGuiStyle.rgb14, value2),
         value5 - 22.0F * value6
      );
      settingRenderContext.drawDescription(currentColorSetting.description, value3, value4 - 1.0F * value6, value5 * 0.5F, 8.0F * value6);
      float[] floatArray2 = settingRenderContext.getComputeIfAbsent(currentColorSetting);
      int hSBtoRGB = opaque(Color.HSBtoRGB(floatArray2[0], floatArray2[1], floatArray2[2]));
      float value7 = value3 + value5 - 3.72F * value6;
      float value8 = value4 + 3.0F * value6;
      Render2D.drawImage8(
         "assets/apple/textures/gui/clickgui/picker.png",
         value7 - 13.31F * value6,
         value8 - 3.05F * value6,
         6.1F * value6,
         6.1F * value6,
         0.0F,
         UiTheme.withAlpha(ClickGuiStyle.rgb2, 0.35F)
      );
      Render2D.drawCircle3(value7, value8, 2.81F * value6, hSBtoRGB);
      Render2D.drawCircle(value7, value8, 3.72F * value6, 0.5F * value6, UiTheme.withAlpha(hSBtoRGB, 0.4F));
      settingRenderContext.openPopup(
         value3 + value5 / 2.0F,
         value4 - 1.5F * value6,
         value5 / 2.0F,
         9.0F * value6,
         floatArray,
         () -> settingRenderContext.object = settingRenderContext.object == currentColorSetting ? null : currentColorSetting
      );
      int identityHashCode2 = System.identityHashCode(currentColorSetting);
      boolean flag = settingRenderContext.object == currentColorSetting;
      float value9 = settingRenderContext.animate("colorpop:" + identityHashCode2, flag ? 1.0F : 0.0F);
      if (value9 < 0.01F) {
         return 7.0F * value6;
      }

      float value10 = value7 + 31.6F * value6;
      float value11 = value4 - 2.0F * value6;
      settingRenderContext.runnables
         .add(
            () -> {
               float[] floatArray3 = settingRenderContext.getComputeIfAbsent(currentColorSetting);
               float value12 = settingRenderContext.animate("colorS:" + identityHashCode2, floatArray3[1]);
               float value13 = settingRenderContext.animate("colorB:" + identityHashCode2, floatArray3[2]);
               float value14 = settingRenderContext.animate("colorH:" + identityHashCode2, floatArray3[0]);
               float value15 = 4.0F * value6;
               float value16 = 58.0F * value6;
               float value17 = 40.0F * value6;
               float value18 = 3.5F * value6;
               float value19 = value16 + value15 * 2.0F;
               float value20 = value15 + value17 + value15 + value18 + value15;
               float value21 = value10 - value19;
               float value22 = Math.max(4.0F * value6, value11 - value20) + (1.0F - value9) * 5.0F * value6;
               if (flag) {
                  settingRenderContext.openPopup(-100000.0F, -100000.0F, 200000.0F, 200000.0F, null, () -> settingRenderContext.object = null);
               }

               Render2D.pushAlpha(value9);
               Render2D.drawBlur4(
                  value21 + 0.4F * value6,
                  value22 + 0.4F * value6,
                  value19 - 0.8F * value6,
                  value20 - 0.8F * value6,
                  4.1F * value6,
                  15.0F,
                  1.0F,
                  -1
               );
               Render2D.drawRect2(value21, value22, value19, value20, 4.5F * value6, ClickGuiStyle.rgb37);
               Render2D.drawOutline2(value21, value22, value19, value20, 4.5F * value6, 0.5F, ClickGuiStyle.rgb38);
               float value23 = value21 + value15;
               float value24 = value22 + value15;
               int hSBtoRGB2 = opaque(Color.HSBtoRGB(value14, 1.0F, 1.0F));
               Render2D.drawRectUniform(
                  value23,
                  value24,
                  value16,
                  value17,
                  2.5F * value6,
                  UiTheme.rgb,
                  hSBtoRGB2,
                  hSBtoRGB2,
                  UiTheme.rgb
               );
               Render2D.drawRectUniform(value23, value24, value16, value17, 2.5F * value6, 0, 0, -16777216, -16777216);
               Render2D.drawOutline2(value23, value24, value16, value17, 2.5F * value6, 0.5F, 1023410176);
               float value25 = value23 + value12 * value16;
               float value26 = value24 + (1.0F - value13) * value17;
               Render2D.drawCircle3(
                  value25, value26, 2.2F * value6, opaque(Color.HSBtoRGB(value14, value12, value13))
               );
               Render2D.drawCircle(value25, value26, 2.6F * value6, 0.8F * value6, UiTheme.rgb);
               float value27 = value24 + value17 + value15;
               Render2D.drawHuePicker(value23, value27, value16, value18, 1.0F);
               float value28 = value23 + value14 * value16;
               Render2D.drawCircle3(value28, value27 + value18 / 2.0F, 2.2F * value6, hSBtoRGB2);
               Render2D.drawCircle(
                  value28, value27 + value18 / 2.0F, 2.6F * value6, 0.8F * value6, UiTheme.rgb
               );
               Render2D.popAlpha();
               if (flag) {
                  settingRenderContext.openPopup(value23, value24, value16, value17, null, () -> {
                     settingRenderContext.colorSetting = currentColorSetting;
                     settingRenderContext.count2 = 0;
                  });
                  settingRenderContext.openPopup(value23, value27 - 2.0F * value6, value16, value18 + 4.0F * value6, null, () -> {
                     settingRenderContext.colorSetting = currentColorSetting;
                     settingRenderContext.count2 = 1;
                  });
                  settingRenderContext.valueByKey3
                     .put(
                        currentColorSetting,
                        new float[]{value23, value24, value16, value17, value23, value27, value16, value18}
                     );
               }
            }
         );
      return 7.0F * value6;
   }

   @Override
   public boolean supports(Setting<?> value) {
      return value instanceof ColorSetting;
   }

   private static int opaque(int count) {
      return 0xFF000000 | count & 16777215;
   }
}
