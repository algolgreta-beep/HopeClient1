package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.setting.MultiChoiceSetting;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.Setting;

public final class MultiChoiceSettingRenderer implements SettingRenderer {
   @Override
   public boolean supports(Setting<?> value) {
      return value instanceof MultiChoiceSetting;
   }

   @Override
   public float render(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      MultiChoiceSetting multiChoiceSetting = (MultiChoiceSetting)value;
      float value6 = settingRenderContext.scale;
      settingRenderContext.drawLabel(
         multiChoiceSetting.name,
         value3,
         value4,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb13, ClickGuiStyle.rgb14, value2),
         value5 - 8.0F * value6
      );
      settingRenderContext.drawDescription(multiChoiceSetting.description, value3, value4 - 1.0F * value6, value5 * 0.6F, 8.0F * value6);
      FontText.drawText(
         FontFace.SF,
         "Выбрано: " + multiChoiceSetting.getSelectedCount(),
         value3,
         value4 + 7.5F * value6,
         5.5F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb17, ClickGuiStyle.rgb18, value2)
      );
      float value7 = settingRenderContext.animate("mspop:" + System.identityHashCode(multiChoiceSetting), settingRenderContext.object == multiChoiceSetting ? 1.0F : 0.0F);
      float value8 = value3 + value5 - 2.2F * value6;
      float value9 = value4 + 6.0F * value6;
      Render2D.drawImage2(
         "assets/apple/textures/gui/clickgui/chevright.png",
         value8 - 2.75F * value6,
         value9 - 2.75F * value6,
         5.5F * value6,
         0.0F,
         180.0F - value7 * 180.0F,
         value8,
         value9,
         UiTheme.lerpColor(ClickGuiStyle.rgb11, ClickGuiStyle.rgb12, value2)
      );
      settingRenderContext.openPopup(
         value3,
         value4 - 1.5F * value6,
         value5,
         15.0F * value6,
         floatArray,
         () -> settingRenderContext.object = settingRenderContext.object == multiChoiceSetting ? null : multiChoiceSetting
      );
      if (value7 > 0.01F) {
         SettingOptionPopup.open(
            settingRenderContext,
            value3 + value5,
            value4,
            multiChoiceSetting.getOptions(),
            multiChoiceSetting::isIndexSelected,
            multiChoiceSetting::toggleIndex,
            false,
            value7,
            settingRenderContext.object == multiChoiceSetting
         );
      }

      return 13.5F * value6;
   }

   @Override
   public float getHeight(SettingRenderContext settingRenderContext, Setting<?> value, float value2) {
      return 13.5F * settingRenderContext.scale;
   }
}
