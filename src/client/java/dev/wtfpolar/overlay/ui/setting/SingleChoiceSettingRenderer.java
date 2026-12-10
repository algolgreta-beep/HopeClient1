package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.Setting;
import dev.wtfpolar.overlay.setting.SingleChoiceSetting;

import java.util.List;

public final class SingleChoiceSettingRenderer implements SettingRenderer {
   @Override
   public boolean supports(Setting<?> value) {
      return value instanceof SingleChoiceSetting;
   }

   private float renderSegmented(SettingRenderContext settingRenderContext, SingleChoiceSetting singleChoiceSetting, int count, float value) {
      float value2 = settingRenderContext.animateToggle("seg:" + System.identityHashCode(singleChoiceSetting) + ":" + count, singleChoiceSetting.getSelectedIndex() == count);
      return Math.min(
         value,
         FontText.textWidth(FontFace.SF, singleChoiceSetting.getOptions().get(count), 6.0F * settingRenderContext.scale)
            + 8.6F * settingRenderContext.scale
            + value2 * 6.2F * settingRenderContext.scale
      );
   }

   @Override
   public float render(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      SingleChoiceSetting singleChoiceSetting = (SingleChoiceSetting)value;
      float value6 = settingRenderContext.scale;
      float value7 = Math.min(FontText.textWidth(FontFace.SF, singleChoiceSetting.getSelectedOption(), 6.0F * value6), value5 * 0.5F);
      settingRenderContext.drawLabel(
         singleChoiceSetting.name,
         value3,
         value4,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb13, ClickGuiStyle.rgb14, value2),
         value5 - value7 - 4.0F * value6
      );
      settingRenderContext.drawDescription(singleChoiceSetting.description, value3, value4 - 1.0F * value6, value5 - value7 - 4.0F * value6, 8.0F * value6);
      settingRenderContext.drawLabel(
         singleChoiceSetting.getSelectedOption(),
         value3 + value5 - value7,
         value4,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb32, ClickGuiStyle.rgb31, value2),
         value5 * 0.5F
      );
      float value8 = value3;
      float value9 = value4 + 9.55F * value6;
      List<String> options = singleChoiceSetting.getOptions();

      for (int index = 0; index < options.size(); index++) {
         float value10 = this.renderSegmented(settingRenderContext, singleChoiceSetting, index, value5);
         if (value8 + value10 > value3 + value5 + 0.01F && value8 > value3) {
            value8 = value3;
            value9 += 11.320001F * value6;
         }

         float value11 = settingRenderContext.animateToggle("seg:" + System.identityHashCode(singleChoiceSetting) + ":" + index, singleChoiceSetting.getSelectedIndex() == index);
         Render2D.drawRect2(
            value8,
            value9,
            value10,
            9.77F * value6,
            2.0F * value6,
            UiTheme.lerpColor(ClickGuiStyle.rgb29, ClickGuiStyle.rgb27, value11)
         );
         Render2D.drawOutline2(
            value8,
            value9,
            value10,
            9.77F * value6,
            2.0F * value6,
            0.5F,
            UiTheme.lerpColor(ClickGuiStyle.rgb30, ClickGuiStyle.rgb28, value11)
         );
         if (value11 > 0.01F) {
            Render2D.drawImage8(
               "assets/apple/textures/gui/clickgui/check.png",
               value8 + 3.9F * value6,
               value9 + (9.77F * value6 - 4.7F * value6) / 2.0F,
               4.7F * value6,
               4.7F * value6,
               0.0F,
               UiTheme.withAlpha(ClickGuiStyle.rgb31, value11)
            );
         }

         settingRenderContext.drawLabel(
            options.get(index),
            value8 + 4.3F * value6 + value11 * 6.2F * value6,
            value9 + 1.4F * value6,
            6.0F * value6,
            UiTheme.lerpColor(ClickGuiStyle.rgb32, ClickGuiStyle.rgb31, value11),
            value10 - 8.6F * value6 - value11 * 6.2F * value6
         );
         int index2 = index;
         settingRenderContext.openPopup(value8, value9, value10, 9.77F * value6, floatArray, () -> singleChoiceSetting.selectIndex(index2));
         value8 += value10 + 1.55F * value6;
      }

      return 7.0F * value6 + 2.55F * value6 + this.renderDropdown(settingRenderContext, singleChoiceSetting, value5);
   }

   @Override
   public float getHeight(SettingRenderContext settingRenderContext, Setting<?> singleChoiceSetting, float value) {
      return 7.0F * settingRenderContext.scale + 2.55F * settingRenderContext.scale + this.renderDropdown(settingRenderContext, (SingleChoiceSetting)singleChoiceSetting, value);
   }

   private float renderDropdown(SettingRenderContext settingRenderContext, SingleChoiceSetting singleChoiceSetting, float value) {
      float value2 = settingRenderContext.scale;
      float value3 = 1.0F;
      float value4 = 0.0F;

      for (int index = 0; index < singleChoiceSetting.getOptions().size(); index++) {
         if (value4 + this.renderSegmented(settingRenderContext, singleChoiceSetting, index, value) > value + 0.01F && value4 > 0.0F) {
            value3++;
            value4 = 0.0F;
         }

         value4 += this.renderSegmented(settingRenderContext, singleChoiceSetting, index, value) + 1.55F * value2;
      }

      return value3 * 9.77F * value2 + (value3 - 1.0F) * 1.55F * value2;
   }
}
