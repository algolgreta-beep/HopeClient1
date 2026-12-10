package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.render.RectDrawData;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.setting.BooleanSetting;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.Setting;

public final class BooleanSettingRenderer implements SettingRenderer {
   @Override
   public float getHeight(SettingRenderContext settingRenderContext, Setting<?> value, float value2) {
      return 7.0F * settingRenderContext.scale;
   }

   @Override
   public boolean supports(Setting<?> value) {
      return value instanceof BooleanSetting;
   }

   @Override
   public float render(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      BooleanSetting booleanSetting = (BooleanSetting)value;
      float value6 = settingRenderContext.scale;
      float value7 = settingRenderContext.animateToggle("cb:" + System.identityHashCode(booleanSetting), booleanSetting.isChecked());
      settingRenderContext.drawLabel(
         booleanSetting.name,
         value3,
         value4,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb13, ClickGuiStyle.rgb14, value2),
         value5 - 15.0F * value6
      );
      settingRenderContext.drawDescription(booleanSetting.description, value3, value4 - 1.0F * value6, value5 - 15.0F * value6, 8.0F * value6);
      float value8 = 10.74F * value6;
      float value9 = 6.64F * value6;
      float value10 = value3 + value5 - value8;
      float value11 = value4;
      int count = UiTheme.lerpColor(ClickGuiStyle.rgb22, ClickGuiStyle.rgb24, value2);
      int count2 = UiTheme.lerpColor(ClickGuiStyle.rgb26, ClickGuiStyle.rgb2, value2);
      Render2D.drawRectData(
         new RectDrawData(
               value10,
               value11,
               value8,
               value9,
               value9 / 2.0F,
               value9 / 2.0F,
               value9 / 2.0F,
               value9 / 2.0F,
               Render2D.applyAlpha(UiTheme.lerpColor(count, count2, value7))
            )
            .withSmoothness(0.5F)
      );
      float value12 = 4.88F * value6;
      float value13 = value10 + 0.93F * value6 + value7 * (value8 - value12 - 1.86F * value6);
      Render2D.drawCircle2(
         value13 + value12 / 2.0F,
         value11 + value9 / 2.0F,
         value12 / 2.0F,
         0.5F,
         Render2D.applyAlpha(
            UiTheme.lerpColor(
               UiTheme.lerpColor(ClickGuiStyle.rgb23, ClickGuiStyle.rgb25, value2),
               UiTheme.rgb,
               value7
            )
         )
      );
      settingRenderContext.openPopup(
         value10 - 2.0F * value6,
         value11 - 2.0F * value6,
         value8 + 4.0F * value6,
         value9 + 4.0F * value6,
         floatArray,
         booleanSetting::toggleValue
      );
      return 7.0F * value6;
   }
}
