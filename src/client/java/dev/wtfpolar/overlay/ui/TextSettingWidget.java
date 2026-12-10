package dev.wtfpolar.overlay.ui;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.ui.setting.SettingRenderer;
import dev.wtfpolar.overlay.ui.UiTheme;
import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.ui.setting.SettingRenderContext;
import dev.wtfpolar.overlay.setting.Setting;
import dev.wtfpolar.overlay.setting.TextSetting;

public final class TextSettingWidget implements SettingRenderer {
   @Override
   public float getHeight(SettingRenderContext settingRenderContext, Setting<?> value, float value2) {
      return 7.0F * settingRenderContext.scale;
   }

   @Override
   public boolean supports(Setting<?> value) {
      return value instanceof TextSetting;
   }

   @Override
   public float render(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      TextSetting currentTextSetting = (TextSetting)value;
      float value6 = settingRenderContext.scale;
      boolean flag = settingRenderContext.textSetting == currentTextSetting;
      boolean isEmpty = currentTextSetting.getValue().isEmpty();
      String placeholder = currentTextSetting.getPlaceholder().isEmpty() ? "Введите текст" : currentTextSetting.getPlaceholder();
      float value7 = value5 * 0.55F;
      float value8 = Math.min(
         FontText.textWidth(FontFace.SF, isEmpty ? placeholder : currentTextSetting.getValue(), 6.0F * value6)
            + (flag ? 2.0F * value6 : 0.0F),
         value7
      );
      settingRenderContext.drawLabel(
         currentTextSetting.name,
         value3,
         value4,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb13, ClickGuiStyle.rgb14, value2),
         value5 - value8 - 5.0F * value6
      );
      settingRenderContext.drawDescription(currentTextSetting.description, value3, value4 - 1.0F * value6, value5 * 0.4F, 8.0F * value6);
      float value9 = settingRenderContext.animate("inputHint:" + System.identityHashCode(currentTextSetting), isEmpty ? 1.0F : 0.0F);
      if (value9 > 0.01F) {
         float value10 = Math.min(FontText.textWidth(FontFace.SF, placeholder, 6.0F * value6), value7);
         settingRenderContext.drawLabel(
            placeholder,
            value3 + value5 - value10 - (flag ? 2.0F * value6 : 0.0F),
            value4,
            6.0F * value6,
            UiTheme.withAlpha(
               UiTheme.lerpColor(ClickGuiStyle.rgb17, ClickGuiStyle.rgb18, value2),
               (flag ? 0.55F : 1.0F) * value9
            ),
            value7
         );
      }

      if (flag) {
         float value10 = Math.min(FontText.textWidth(FontFace.SF, currentTextSetting.getValue(), 6.0F * value6), value7);
         settingRenderContext.drawSelection(
            currentTextSetting,
            value3 + value5 - value10 - 2.0F * value6,
            value4,
            6.0F * value6,
            UiTheme.lerpColor(ClickGuiStyle.rgb15, ClickGuiStyle.rgb2, value2)
         );
      } else if (!isEmpty) {
         settingRenderContext.drawLabel(
            currentTextSetting.getValue(),
            value3 + value5 - value8,
            value4,
            6.0F * value6,
            UiTheme.lerpColor(ClickGuiStyle.rgb15, ClickGuiStyle.rgb2, value2),
            value7
         );
      }

      settingRenderContext.openPopup(value3 + value5 / 2.0F, value4 - 1.5F * value6, value5 / 2.0F, 9.0F * value6, floatArray, () -> {
         settingRenderContext.textSetting = currentTextSetting;
         currentTextSetting.moveToEnd(false);
      });
      return 7.0F * value6;
   }
}
