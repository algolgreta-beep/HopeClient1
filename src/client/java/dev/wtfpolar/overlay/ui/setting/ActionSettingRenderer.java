package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.setting.ActionSetting;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.Setting;

public final class ActionSettingRenderer implements SettingRenderer {
   @Override
   public float render(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      ActionSetting actionSetting = (ActionSetting)value;
      float value6 = settingRenderContext.scale;
      float value7 = Math.max(
         18.0F * value6, FontText.textWidth(FontFace.SF, actionSetting.getButtonLabel(), 6.0F * value6) + 9.5F * value6
      );
      settingRenderContext.drawLabel(
         actionSetting.name,
         value3,
         value4 + 1.3F * value6,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb13, ClickGuiStyle.rgb14, value2),
         value5 - value7 - 4.0F * value6
      );
      settingRenderContext.drawDescription(actionSetting.description, value3, value4, value5 * 0.5F, 9.6F * value6);
      float value8 = value3 + value5 - value7;
      float value9 = settingRenderContext.animateToggle(
         "btn:" + System.identityHashCode(actionSetting),
         UiTheme.isHovered(settingRenderContext.mouseX, settingRenderContext.mouseY, value8, value4, value7, 9.57F * value6)
      );
      Render2D.drawRect2(
         value8,
         value4,
         value7,
         9.57F * value6,
         2.5F * value6,
         UiTheme.lerpColor(
            UiTheme.withAlpha(ClickGuiStyle.rgb2, 0.55F + 0.45F * value2),
            UiTheme.lerpColor(ClickGuiStyle.rgb2, UiTheme.rgb, 0.12F),
            value9
         )
      );
      Render2D.drawOutline2(value8, value4, value7, 9.57F * value6, 2.5F * value6, 0.5F, ClickGuiStyle.rgb43);
      FontText.drawText(
         FontFace.SF,
         actionSetting.getButtonLabel(),
         value8 + (value7 - FontText.textWidth(FontFace.SF, actionSetting.getButtonLabel(), 6.0F * value6)) / 2.0F,
         value4 + 1.8F * value6,
         6.0F * value6,
         UiTheme.rgb
      );
      settingRenderContext.openPopup(value8, value4, value7, 9.57F * value6, floatArray, actionSetting::runAction);
      return 9.6F * value6;
   }

   @Override
   public float getHeight(SettingRenderContext settingRenderContext, Setting<?> value, float value2) {
      return 9.6F * settingRenderContext.scale;
   }

   @Override
   public boolean supports(Setting<?> value) {
      return value instanceof ActionSetting;
   }
}
