package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.render.Render2D;

import java.util.List;
import java.util.function.IntConsumer;
import java.util.function.IntPredicate;

public final class SettingOptionPopup {
   public static void open(
      SettingRenderContext settingRenderContext,
      float value,
      float value2,
      List<String> list,
      IntPredicate intPredicate,
      IntConsumer intConsumer,
      boolean flag,
      float value4,
      boolean flag2
   ) {
      settingRenderContext.runnables
         .add(
            () -> {
               float value5 = settingRenderContext.scale;
               float value6 = 0.0F;

               for (String text : list) {
                  value6 = Math.max(value6, FontText.textWidth(FontFace.SF, text, 6.0F * value5));
               }

               float value7 = 8.93F * value5;
               float text = 10.74F * value5;
               float value8 = SettingRenderContext.max2(
                  value6 + 5.3F * value5 + 4.0F * value5 + text + 5.3F * value5, 52.4F * value5, 110.0F * value5
               );
               float value9 = Math.min(list.size(), 10) * value7;
               float value10 = 6.6F * value5 + value9;
               float value11 = value - value8 - 2.2F * value5;
               float value12 = Math.max(4.0F * value5, value2 - value10 - 1.0F * value5) + (1.0F - value4) * 5.0F * value5;
               float value13 = value12 + 3.3F * value5;
               float value14 = Math.max(0.0F, list.size() * value7 - value9);
               float value15 = SettingRenderContext.max2(settingRenderContext.floatByKey.getOrDefault(list, 0.0F), 0.0F, value14);
               settingRenderContext.floatByKey.put(list, value15);
               float value16 = settingRenderContext.animate("popupScroll:" + System.identityHashCode(list), value15);
               if (flag2) {
                  settingRenderContext.openPopup(-100000.0F, -100000.0F, 200000.0F, 200000.0F, null, () -> settingRenderContext.object = null);
                  settingRenderContext.object2 = list;
                  settingRenderContext.values = new float[]{value11, value12, value8, value10};
                  settingRenderContext.value3 = value14;
               }

               Render2D.pushAlpha(value4);
               Render2D.drawBlur4(
                  value11 + 0.4F * value5,
                  value12 + 0.4F * value5,
                  value8 - 0.8F * value5,
                  value10 - 0.8F * value5,
                  4.1F * value5,
                  15.0F,
                  1.0F,
                  -1
               );
               Render2D.drawRect2(value11, value12, value8, value10, 4.5F * value5, ClickGuiStyle.rgb37);
               Render2D.drawOutline2(value11, value12, value8, value10, 4.5F * value5, 0.5F, ClickGuiStyle.rgb38);
               float[] floatArray = new float[]{value11, value13, value8, value9};
               Render2D.pushScissor(settingRenderContext.drawContext, floatArray[0], floatArray[1], floatArray[2], floatArray[3]);

               for (int index = 0; index < list.size(); index++) {
                  float value18 = value12 + 4.3F * value5 + index * value7 - value16;
                  if (!(value18 + value7 < value13) && !(value18 - value7 > value13 + value9)) {
                     float value19 = settingRenderContext.animateToggle(
                        "popupOpt:" + System.identityHashCode(list) + ":" + index, intPredicate.test(index)
                     );
                     settingRenderContext.drawLabel(
                        list.get(index),
                        value11 + 5.3F * value5,
                        value18,
                        6.0F * value5,
                        UiTheme.lerpColor(ClickGuiStyle.rgb32, ClickGuiStyle.rgb31, value19),
                        value8 - 5.3F * value5 - 4.0F * value5 - text - 5.3F * value5
                     );
                     settingRenderContext.drawRect(value11 + value8 - 5.3F * value5 - text, value18 - 0.2F * value5, value19);
                     int index2 = index;
                     if (flag2) {
                        settingRenderContext.openPopup(value11, value18 - 1.2F * value5, value8, value7, floatArray, () -> {
                           intConsumer.accept(index2);
                           if (flag) {
                              settingRenderContext.object = null;
                           }
                        });
                     }
                  }
               }

               Render2D.popScissor(settingRenderContext.drawContext);
               if (value14 > 0.0F) {
                  float value17 = value9 - 2.0F * value5;
                  float value18 = Math.max(6.0F * value5, value17 * value9 / (list.size() * value7));
                  Render2D.drawRect2(
                     value11 + value8 - 2.4F * value5,
                     value13 + 1.0F * value5 + (value17 - value18) * (value16 / value14),
                     1.1F * value5,
                     value18,
                     0.55F * value5,
                     UiTheme.withAlpha(UiTheme.rgb, 0.32F)
                  );
               }

               Render2D.popAlpha();
            }
         );
   }

   private SettingOptionPopup() {
   }
}
