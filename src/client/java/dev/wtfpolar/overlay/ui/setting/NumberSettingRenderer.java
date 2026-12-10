package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.setting.NumberSetting;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.Setting;

public final class NumberSettingRenderer implements SettingRenderer {
   @Override
   public float render(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      NumberSetting currentNumberSetting = (NumberSetting)value;
      float value6 = settingRenderContext.scale;
      String displayValue = currentNumberSetting.getDisplayValue();
      settingRenderContext.drawLabel(
         currentNumberSetting.name,
         value3,
         value4,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb13, ClickGuiStyle.rgb14, value2),
         value5 - FontText.textWidth(FontFace.SF, displayValue, 6.0F * value6) - 4.0F * value6
      );
      settingRenderContext.drawDescription(currentNumberSetting.description, value3, value4 - 1.0F * value6, value5 * 0.6F, 8.0F * value6);
      FontText.drawText(
         FontFace.SF,
         displayValue,
         value3 + value5 - FontText.textWidth(FontFace.SF, displayValue, 6.0F * value6),
         value4,
         6.0F * value6,
         UiTheme.lerpColor(
            UiTheme.lerpColor(ClickGuiStyle.rgb15, ClickGuiStyle.rgb2, value2),
            -43691,
            settingRenderContext.animate("sliderDanger:" + System.identityHashCode(currentNumberSetting), currentNumberSetting.isAutomatic() ? 1.0F : 0.0F)
         )
      );
      float value7 = value4 + 9.65F * value6;
      float value8 = 1.63F * value6;
      Render2D.drawRect2(
         value3,
         value7,
         value5,
         value8,
         value8 / 2.0F,
         UiTheme.lerpColor(ClickGuiStyle.rgb33, ClickGuiStyle.rgb36, value2)
      );
      float value9 = settingRenderContext.animate("slider:" + System.identityHashCode(currentNumberSetting), currentNumberSetting.getFraction());
      float value10 = Math.max(3.0F * value6, value9 * value5);
      Render2D.drawRect2(
         value3,
         value7,
         value10,
         value8,
         value8 / 2.0F,
         UiTheme.lerpColor(ClickGuiStyle.rgb35, ClickGuiStyle.rgb2, value2)
      );
      float value11 = 2.97F * value6;
      Render2D.drawRect2(
         value3 + value10 - value11 / 2.0F - 0.5F * value6,
         value7 + value8 / 2.0F - value11 / 2.0F,
         value11,
         value11,
         value11 / 2.0F,
         UiTheme.rgb
      );
      settingRenderContext.valueByKey2.put(currentNumberSetting, new float[]{value3, value5});
      settingRenderContext.openPopupFull(
         value3,
         value7 - 2.5F * value6,
         value5,
         value8 + 5.0F * value6,
         floatArray,
         () -> settingRenderContext.numberSetting = currentNumberSetting,
         () -> currentNumberSetting.setValue(settingRenderContext.getComputeIfAbsent2(currentNumberSetting, currentNumberSetting.floatValue()))
      );
      return 13.3F * value6;
   }

   @Override
   public float getHeight(SettingRenderContext settingRenderContext, Setting<?> value, float value2) {
      return 13.3F * settingRenderContext.scale;
   }

   @Override
   public boolean supports(Setting<?> value) {
      return value instanceof NumberSetting;
   }
}
