package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.KeybindSettingWidget;
import dev.wtfpolar.overlay.setting.Setting;
import dev.wtfpolar.overlay.ui.TextSettingWidget;

public final class SettingRendererRegistry {
   private static final SettingRenderer[] renderers = new SettingRenderer[]{
      new BooleanSettingRenderer(),
      new NumberSettingRenderer(),
      new MultiChoiceSettingRenderer(),
      new SingleChoiceSettingRenderer(),
      new ColorSettingRenderer(),
      new KeybindSettingWidget(),
      new TextSettingWidget(),
      new ActionSettingRenderer()
   };

   private static SettingRenderer rendererFor(Setting<?> value) {
      for (SettingRenderer settingRenderer : renderers) {
         if (settingRenderer.supports(value)) {
            return settingRenderer;
         }
      }

      return null;
   }

   public static float render2(
      SettingRenderContext settingRenderContext, Setting<?> value, float value2, float value3, float value4, float value5, float[] floatArray
   ) {
      SettingRenderer settingRenderer = rendererFor(value);
      return settingRenderer != null
         ? settingRenderer.render(settingRenderContext, value, value2, value3, value4, value5, floatArray)
         : Math.max(settingRenderContext.labelHeight(value.description, value5), 14.0F * settingRenderContext.scale);
   }

   public static float measure(SettingRenderContext settingRenderContext, Setting<?> value, float value2) {
      SettingRenderer settingRenderer = rendererFor(value);
      return settingRenderer != null
         ? settingRenderer.getHeight(settingRenderContext, value, value2)
         : Math.max(settingRenderContext.labelHeight(value.description, value2), 14.0F * settingRenderContext.scale);
   }

   private SettingRendererRegistry() {
   }
}
