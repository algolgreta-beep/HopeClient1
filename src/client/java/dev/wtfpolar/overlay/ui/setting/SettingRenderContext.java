package dev.wtfpolar.overlay.ui.setting;

import dev.wtfpolar.overlay.ui.AnimatedValue;
import dev.wtfpolar.overlay.ui.ClickGuiStyle;
import dev.wtfpolar.overlay.setting.ColorSetting;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.GuiEffectsState;
import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.RectDrawData;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.util.Colors;
import dev.wtfpolar.overlay.render.FontFace;
import dev.wtfpolar.overlay.setting.KeybindSetting;
import dev.wtfpolar.overlay.module.Module;
import dev.wtfpolar.overlay.setting.NumberSetting;
import dev.wtfpolar.overlay.render.Render2D;
import dev.wtfpolar.overlay.setting.TextSetting;

import java.awt.Color;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.gui.DrawContext;

public final class SettingRenderContext {
   public static final float value = 30.0F;
   public DrawContext drawContext;
   public float scale = 1.0F;
   public float mouseX;
   public float mouseY;
   private final Map<String, AnimatedValue> animatedValueByKey = new HashMap<>();
   private final Map<Object, AnimatedValue> animatedValueByKey2 = new IdentityHashMap<>();
   private final Map<SettingRenderContext.SettingRenderContextEntry3, List<String>> value2 = new LinkedHashMap<SettingRenderContext.SettingRenderContextEntry3, List<String>>(64, 0.75F, true) {
      @Override
      protected boolean removeEldestEntry(Entry<SettingRenderContext.SettingRenderContextEntry3, List<String>> list) {
         return this.size() > 256;
      }
   };
   private final Map<Object, Boolean> booleanByKey = new HashMap<>();
   private final Map<Object, Object> objectByKey = new IdentityHashMap<>();
   private final Map<ColorSetting, float[]> valueByKey = new IdentityHashMap<>();
   public final Map<Object, float[]> valueByKey2 = new IdentityHashMap<>();
   public final Map<Object, float[]> valueByKey3 = new IdentityHashMap<>();
   public final List<SettingRenderContext.SettingRenderContextEntry2> settingRenderContextEntry2s = new ArrayList<>();
   public int count;
   public NumberSetting numberSetting;
   public ColorSetting colorSetting;
   public int count2;
   public TextSetting textSetting;
   public KeybindSetting keybindSetting;
   public Module module;
   public SettingRenderContext.SettingRenderContextEntry settingRenderContextEntry;
   public String text2 = "";
   public Object object;
   public String text3;
   public String text4 = "";
   public final List<Runnable> runnables = new ArrayList<>();
   private Map<String, long[]> valueByKey4 = new HashMap<>();
   public Map<Object, Float> floatByKey = new IdentityHashMap<>();
   public Object object2;
   public float[] values;
   public float value3;

   private List<String> wrapLines(String text5, float value4, float value5) {
      SettingRenderContext.SettingRenderContextEntry3 settingRenderContextEntry3 = new SettingRenderContext.SettingRenderContextEntry3(text5, value4, value5);
      List<String> list = this.value2.get(settingRenderContextEntry3);
      if (list == null) {
         list = List.copyOf(UiTheme.wrapText(FontFace.SF, text5, value4, value5));
         this.value2.put(settingRenderContextEntry3, list);
      }

      return list;
   }

   public void drawSelection(TextSetting newTextSetting, float value4, float value5, float value6, int count3) {
      if (newTextSetting.hasSelection()) {
         Render2D.drawRect2(
            value4 + FontText.textWidth(FontFace.SF, newTextSetting.getValue().substring(0, newTextSetting.getSelectionStart()), value6),
            value5 - 1.0F * this.scale,
            FontText.textWidth(
               FontFace.SF, newTextSetting.getValue().substring(newTextSetting.getSelectionStart(), newTextSetting.getSelectionEnd()), value6
            ),
            value6 + 2.0F * this.scale,
            1.0F * this.scale,
            UiTheme.withAlpha(UiTheme.rgb7, 0.4F)
         );
      }

      FontText.drawText(FontFace.SF, newTextSetting.getValue(), value4, value5, value6, count3);
      if (System.currentTimeMillis() / 530L % 2L == 0L) {
         Render2D.drawRect2(
            value4 + FontText.textWidth(FontFace.SF, newTextSetting.getValue().substring(0, newTextSetting.getCaret()), value6),
            value5 - 0.5F * this.scale,
            0.5F * this.scale,
            value6 + 1.0F * this.scale,
            0.25F * this.scale,
            count3
         );
      }
   }

   public void drawField(float value4, float value5, float value6, float value7, float value8, int count3) {
      Render2D.drawBlur2(value4, value5, value6, value7, value8);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb46);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb48);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb49);
      Render2D.drawOutline2(value4, value5, value6, value7, value8, 0.3F, count3);
   }

   public static float max2(float value4, float value5, float value6) {
      return Math.max(value5, Math.min(value6, value4));
   }

   public static String caret() {
      return System.currentTimeMillis() / 500L % 2L == 0L ? "_" : "";
   }

   public void drawCard(float value4, float value5, float value6, float value7, float value8, int count3, int count4) {
      Render2D.drawBlur2(value4, value5, value6, value7, value8);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb46);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb50);
      Render2D.drawRect2(value4, value5, value6, value7, value8, count3);
      Render2D.drawOutline2(value4, value5, value6, value7, value8, 0.3F, count4);
   }

   public float animateToggle(String text5, boolean flag) {
      AnimatedValue animatedValue = this.animatedValueByKey
         .computeIfAbsent(text5, it -> new AnimatedValue(150L).setImmediate(flag ? 1.0 : 0.0));
      animatedValue.setTarget(flag ? 1.0 : 0.0);
      return (float)animatedValue.get();
   }

   public static float[] clampPopup(float[] floatArray, float value4, float value5, float value6, float value7) {
      if (floatArray == null) {
         return new float[]{value4, value5, Math.max(0.0F, value6), Math.max(0.0F, value7)};
      }

      float value8 = Math.max(floatArray[0], value4);
      float value9 = Math.max(floatArray[1], value5);
      float value10 = Math.min(floatArray[0] + floatArray[2], value4 + value6);
      return new float[]{
         value8,
         value9,
         Math.max(0.0F, value10 - value8),
         Math.max(0.0F, Math.min(floatArray[1] + floatArray[3], value5 + value7) - value9)
      };
   }

   public float hoverAnim(String text5) {
      AnimatedValue animatedValue = this.animatedValueByKey.computeIfAbsent(text5, it -> new AnimatedValue(440L));
      animatedValue.setTarget(1.0);
      return (float)animatedValue.get();
   }

   public void drawIcon(String text5, float value4, float value5, float value6, int count3) {
      UiTheme.drawIconCentered(text5, value4, value5 - 0.5F * this.scale, value6, count3);
   }

   public boolean isOrDefault(Object object3, boolean flag) {
      return this.booleanByKey.getOrDefault(object3, flag);
   }

   public void toggleExpanded(Object object3, boolean flag) {
      this.booleanByKey.put(object3, !this.isOrDefault(object3, flag));
   }

   public void openPopupFull(
      float value4, float value5, float value6, float value7, float[] floatArray, Runnable runnable, Runnable runnable2
   ) {
      this.renderPopup(value4, value5, value6, value7, floatArray, runnable, runnable2, null);
   }

   public void flushOverlays() {
      if (!this.runnables.isEmpty()) {
         Render2D.bumpLayer(this.drawContext);
         if (!GuiEffectsState.isFlag()) {
            GuiEffectsState.setFlag2(true);
         }

         this.drawContext.createNewRootLayer();

         try {
            this.drawContext.applyBlur();
         } catch (IllegalStateException exception) {
         }

         Render2D.setBlurQuality(1);

         for (Runnable runnable : List.copyOf(this.runnables)) {
            runnable.run();
         }

         Render2D.bumpLayer(this.drawContext);
         Render2D.setBlurQuality(0);
      }
   }

   public float[] getComputeIfAbsent(ColorSetting newColorSetting) {
      return this.valueByKey
         .computeIfAbsent(
            newColorSetting,
            newColorSetting2 -> new float[]{newColorSetting2.getHue(), newColorSetting2.getSaturation(), newColorSetting2.getBrightness(), newColorSetting2.getAlpha() / 255.0F}
         );
   }

   public void openPopup(float value4, float value5, float value6, float value7, float[] floatArray, Runnable runnable) {
      this.openPopupFull(value4, value5, value6, value7, floatArray, runnable, null);
   }

   public void drawLabelPair(String text5, String text6, float value4, float value5, float value6, float value7) {
      this.drawLabel(
         text5,
         value4,
         value5,
         5.5F * this.scale,
         UiTheme.lerpColor(UiTheme.rgb2, UiTheme.rgb, value7),
         value6
      );
      if (text6 != null && !text6.isEmpty()) {
         float value8 = value5 + 8.0F * this.scale;

         for (String text7 : this.wrapLines(text6, 5.0F * this.scale, value6)) {
            FontText.drawText(
               FontFace.SF,
               text7,
               value4,
               value8,
               5.0F * this.scale,
               UiTheme.lerpColor(UiTheme.rgb3, UiTheme.rgb2, value7)
            );
            value8 += 6.0F * this.scale;
         }
      }
   }

   public float labelHeight(String text5, float value4) {
      int count3 = this.lineCount(text5, value4);
      return 7.0F * this.scale + (count3 > 0 ? 1.0F * this.scale + count3 * 6.0F * this.scale : 0.0F);
   }

   public void drawPopupBackground(float value4, float value5, float value6, float value7, float value8, int count3, int count4) {
      Render2D.drawBlur(value4, value5, value6, value7, value8, -1090519041);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb46);
      Render2D.drawRect2(value4, value5, value6, value7, value8, Colors.scaleAlpha(count3, 0.8F));
      Render2D.drawOutline2(value4, value5, value6, value7, value8, 0.5F, count4);
   }

   public void applyColor(ColorSetting newColorSetting, float[] floatArray) {
      newColorSetting.setValue(
         Math.round(Math.max(0.0F, Math.min(1.0F, floatArray[3])) * 255.0F) << 24 | Color.HSBtoRGB(floatArray[0], floatArray[1], floatArray[2]) & 16777215
      );
   }

   public void renderPopup(
      float value4,
      float value5,
      float value6,
      float value7,
      float[] floatArray,
      Runnable runnable,
      Runnable runnable2,
      Runnable runnable3
   ) {
      if (floatArray != null) {
         float value8 = Math.min(value4 + value6, floatArray[0] + floatArray[2]);
         float value9 = Math.min(value5 + value7, floatArray[1] + floatArray[3]);
         value4 = Math.max(value4, floatArray[0]);
         value5 = Math.max(value5, floatArray[1]);
         value6 = value8 - value4;
         value7 = value9 - value5;
         if (value6 <= 0.0F || value7 <= 0.0F) {
            return;
         }
      }

      this.settingRenderContextEntry2s.add(new SettingRenderContext.SettingRenderContextEntry2(value4, value5, value6, value7, runnable, runnable2, runnable3));
   }

   public float animate(String text5, float value4) {
      AnimatedValue animatedValue = this.animatedValueByKey.computeIfAbsent(text5, it -> new AnimatedValue(150L).setImmediate(value4));
      animatedValue.setTarget(value4);
      return (float)animatedValue.get();
   }

   public static float snap(float value4) {
      float value5 = GuiScale.baseScale() / GuiScale.windowScale();
      return value5 > 1.0E-4F ? Math.round(value4 * value5) / value5 : value4;
   }

   public <T> T getComputeIfAbsent2(Object object3, T t) {
      return (T)(Object)this.objectByKey.computeIfAbsent(object3, it -> t);
   }

   public void drawDivider(float value4, float value5, float value6, float value7, float value8, int count3, int count4) {
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb50);
      Render2D.drawRect2(value4, value5, value6, value7, value8, count3);
      Render2D.drawOutline2(value4, value5, value6, value7, value8, 0.3F, count4);
   }

   public static float toScaled(float value4) {
      return GuiScale.toScaled(value4);
   }

   public void drawButton(float value4, float value5, float value6, float value7, float value8, int count3, int count4) {
      Render2D.drawBlur2(value4, value5, value6, value7, value8);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb46);
      Render2D.drawRect2(value4, value5, value6, value7, value8, Colors.scaleAlpha(count3, 0.8F));
      Render2D.drawOutline2(value4, value5, value6, value7, value8, 0.5F, count4);
   }

   public float expandAnim(Object object3, boolean flag) {
      AnimatedValue animatedValue = this.animatedValueByKey2.get(object3);
      if (animatedValue == null) {
         this.animatedValueByKey2.put(object3, animatedValue = new AnimatedValue(220L).setImmediate(flag ? 1.0 : 0.0));
      }

      animatedValue.setTarget(flag ? 1.0 : 0.0);
      return (float)animatedValue.get();
   }

   public void drawIconRotated(String text5, float value4, float value5, float value6, int count3, float value7) {
      if (Math.abs(value7) < 0.01F) {
         UiTheme.drawIconCentered(text5, value4, value5 - 0.5F * this.scale, value6, count3);
      } else {
         float value8 = value5 - 0.5F * this.scale;
         float[] floatArray = Render2D.textBounds("icons", text5, value6);
         float value9 = value4 - (floatArray[0] + floatArray[2]) / 2.0F;
         Render2D.drawMsdfText4(
            "icons",
            text5,
            value9,
            value8 - (floatArray[1] + floatArray[3]) / 2.0F + 1.0F,
            value6,
            count3,
            value7,
            value4,
            value8 + 1.0F
         );
      }
   }

   public void drawLabel(String text5, float value4, float value5, float value6, int count3, float value7) {
      float value8 = FontText.textWidth(FontFace.SF, text5, value6) - value7;
      if (value8 <= 0.0F) {
         FontText.drawText(FontFace.SF, text5, value4, value5, value6, count3);
      } else {
         String text6 = "marquee:" + text5 + ":" + Math.round(value4) + ":" + Math.round(value7);
         boolean flag = UiTheme.isHovered(
            this.mouseX, this.mouseY, value4, value5 - 1.5F * this.scale, value7, value6 + 3.0F * this.scale
         );
         long currentTimeMillis2 = System.currentTimeMillis();
         long[] longArray = this.valueByKey4.get(text6);
         float value9 = 0.0F;
         if (flag) {
            if (longArray == null) {
               this.valueByKey4.put(text6, longArray = new long[]{currentTimeMillis2, currentTimeMillis2});
            }

            if (currentTimeMillis2 - longArray[1] > 120L) {
               longArray[0] = currentTimeMillis2;
            }

            longArray[1] = currentTimeMillis2;
            long time = Math.max(700L, (long)(value8 / this.scale * 55.0F));
            long time2 = 650L;
            long time3 = currentTimeMillis2 - longArray[0] - 100L;
            long time4 = Math.max(0L, time3) % (2L * (time + time2));
            value9 = time3 < 0L
               ? 0.0F
               : (
                  time4 < time
                     ? (float)time4 / (float)time
                     : (
                        time4 < time + time2
                           ? 1.0F
                           : (
                              time4 < 2L * time + time2
                                 ? 1.0F - (float)(time4 - time - time2) / (float)time
                                 : 0.0F
                           )
                     )
               );
            value9 = value9 * value9 * (3.0F - 2.0F * value9);
         }

         boolean time = longArray != null && currentTimeMillis2 - longArray[1] < 400L;
         float value10 = time ? value8 * this.animate(text6, value9) : 0.0F;
         float time2 = 4.0F * this.scale;
         FontText.drawTextClipped(
            FontFace.SF,
            text5,
            value4 - value10,
            value5,
            value6,
            count3,
            value4,
            value4 + value7,
            time2,
            max2(value10 / time2, 0.0F, 1.0F),
            max2((value8 - value10) / time2, 0.0F, 1.0F)
         );
      }
   }

   public int lineCount(String text5, float value4) {
      return text5 != null && !text5.isEmpty() ? this.wrapLines(text5, 5.0F * this.scale, value4).size() : 0;
   }

   public void drawPanel(float value4, float value5, float value6, float value7, float value8, int count3) {
      Render2D.drawBlur4(value4, value5, value6, value7, value8, 30.0F, 1.0F, ClickGuiStyle.rgb51);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb46);
      Render2D.drawRect2(value4, value5, value6, value7, value8, ClickGuiStyle.rgb47);
      Render2D.drawOutline2(value4, value5, value6, value7, value8, 0.5F, count3);
   }

   public void drawDescription(String text5, float value4, float value5, float value6, float value7) {
      if (text5 != null && !text5.isEmpty()) {
         if (UiTheme.isHovered(this.mouseX, this.mouseY, value4, value5, value6, value7)) {
            this.text3 = text5;
         }
      }
   }

   public void begin(DrawContext drawContext, float newScale, float newMouseX, float newMouseY) {
      this.drawContext = drawContext;
      this.scale = newScale;
      this.mouseX = newMouseX;
      this.mouseY = newMouseY;
      this.settingRenderContextEntry2s.clear();
      this.count = 0;
      this.valueByKey2.clear();
      this.valueByKey3.clear();
      this.text3 = null;
      this.runnables.clear();
      this.object2 = null;
      this.values = null;
   }

   public void drawRect(float value4, float value5, float value6) {
      float value7 = 10.74F * this.scale;
      float value8 = 6.64F * this.scale;
      float value9 = 4.88F * this.scale;
      Render2D.drawRectData(
         new RectDrawData(
               value4,
               value5,
               value7,
               value8,
               value8 / 2.0F,
               value8 / 2.0F,
               value8 / 2.0F,
               value8 / 2.0F,
               Render2D.applyAlpha(UiTheme.lerpColor(ClickGuiStyle.rgb19, ClickGuiStyle.rgb21, value6))
            )
            .withSmoothness(0.5F)
      );
      Render2D.drawCircle2(
         value4 + 0.93F * this.scale + value6 * (value7 - value9 - 1.86F * this.scale) + value9 / 2.0F,
         value5 + value8 / 2.0F,
         value9 / 2.0F,
         0.5F,
         Render2D.applyAlpha(UiTheme.lerpColor(ClickGuiStyle.rgb20, UiTheme.rgb7, value6))
      );
   }

   public interface SettingRenderContextEntry {
      void onKey(int var1);

      void onChar(char var1);
   }

   public record SettingRenderContextEntry2(float x, float y, float w, float h, Runnable action, Runnable rightAction, Runnable middleAction) {
   }

   private record SettingRenderContextEntry3(String text, float size, float width) {
   }
}
