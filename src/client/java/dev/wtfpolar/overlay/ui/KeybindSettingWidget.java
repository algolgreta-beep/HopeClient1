package dev.wtfpolar.overlay.ui;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.setting.KeybindSetting;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.ui.setting.SettingRenderer;
import dev.wtfpolar.overlay.ui.UiTheme;
import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.ui.setting.SettingRenderContext;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.Setting;

public final class KeybindSettingWidget implements SettingRenderer {
   @Override
   public boolean supports(Setting<?> value) {
      return value instanceof KeybindSetting;
   }

   @Override
   public float render(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      KeybindSetting currentKeybindSetting = (KeybindSetting)value;
      float value6 = settingRenderContext.scale;
      String bound = settingRenderContext.keybindSetting == currentKeybindSetting ? "Нажми клавишу" : (currentKeybindSetting.isBound() ? currentKeybindSetting.getKeyName() : "—");
      float value7 = FontText.textWidth(FontFace.SF, bound, 6.0F * value6)
         + (settingRenderContext.keybindSetting == currentKeybindSetting ? 6.6F * value6 : 0.0F);
      settingRenderContext.drawLabel(
         currentKeybindSetting.name,
         value3,
         value4,
         6.0F * value6,
         UiTheme.lerpColor(ClickGuiStyle.rgb13, ClickGuiStyle.rgb14, value2),
         value5 - value7 - 4.0F * value6
      );
      settingRenderContext.drawDescription(currentKeybindSetting.description, value3, value4 - 1.0F * value6, value5 * 0.5F, 8.0F * value6);
      if (settingRenderContext.keybindSetting == currentKeybindSetting) {
         String text = "Нажми клавишу";
         float value8 = FontText.textWidth(FontFace.SF, text, 6.0F * value6);
         FontText.drawText(
            FontFace.SF,
            text,
            value3 + value5 - value8,
            value4,
            6.0F * value6,
            UiTheme.lerpColor(ClickGuiStyle.rgb17, ClickGuiStyle.rgb18, value2)
         );
         Render2D.drawImage8(
            "assets/apple/textures/gui/clickgui/bindkey.png",
            value3 + value5 - value8 - 6.6F * value6,
            value4 + 0.4F * value6,
            5.1F * value6,
            5.1F * value6,
            0.0F,
            UiTheme.lerpColor(ClickGuiStyle.rgb17, ClickGuiStyle.rgb18, value2)
         );
      } else if (currentKeybindSetting.isBound()) {
         float value8 = FontText.textWidth(FontFace.SF, currentKeybindSetting.getKeyName(), 6.0F * value6);
         FontText.drawText(
            FontFace.SF,
            currentKeybindSetting.getKeyName(),
            value3 + value5 - value8,
            value4,
            6.0F * value6,
            UiTheme.lerpColor(ClickGuiStyle.rgb15, ClickGuiStyle.rgb2, value2)
         );
      } else {
         float value8 = FontText.textWidth(FontFace.SF, "—", 6.0F * value6);
         FontText.drawText(
            FontFace.SF,
            "—",
            value3 + value5 - value8,
            value4,
            6.0F * value6,
            UiTheme.lerpColor(ClickGuiStyle.rgb17, ClickGuiStyle.rgb18, value2)
         );
      }

      settingRenderContext.openPopupFull(
         value3 + value5 / 2.0F,
         value4 - 1.5F * value6,
         value5 / 2.0F,
         9.0F * value6,
         floatArray,
         () -> settingRenderContext.keybindSetting = currentKeybindSetting,
         () -> currentKeybindSetting.withKeyCode(-1)
      );
      return 7.0F * value6;
   }

   @Override
   public float getHeight(SettingRenderContext settingRenderContext, Setting<?> value, float value2) {
      return 7.0F * settingRenderContext.scale;
   }
}
