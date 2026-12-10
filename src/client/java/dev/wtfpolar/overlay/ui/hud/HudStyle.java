package dev.wtfpolar.overlay.ui.hud;

import dev.wtfpolar.overlay.render.CornerRadii;
import dev.wtfpolar.overlay.render.FontText;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.render.ThemeColors;
import dev.wtfpolar.overlay.ui.UiTheme;

import dev.wtfpolar.overlay.render.FontFace;

public final class HudStyle {
   public static final float value = 13.0F;
   public static final float value2 = 2.0F;
   public static final float value3 = 11.0F;
   public static final float value4 = 13.0F;
   public static final float value5 = 4.5F;
   private static final CornerRadii cornerRadii2 = CornerRadii.uniform(4.5F);
   private static final CornerRadii cornerRadii3 = CornerRadii.uniform(0.25F);

   public static float contentWidth(float value6, float value7) {
      float value8 = value6 > 0.0F && value7 > 0.0F ? value6 + 4.0F + value7 : value6 + value7;
      return value8 > 0.0F ? 2.0F + value8 + 4.0F : 0.0F;
   }

   public static void drawSeparator(float value6, float value7, float value8, float value9) {
      ShapeDrawing.drawLine(value6, value7 - value9 / 2.0F, 0.5F, value9, accentSoft(1.0F), value8 * 0.3F, cornerRadii3);
   }

   private HudStyle() {
   }

   public static int accentColor(float value6) {
      return UiTheme.withAlpha(ThemeColors.count4, value6);
   }

   public static void drawPanelBlur(
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
      float topLeft,
      ShapeDrawing.ShapeDrawingEntry shapeDrawingEntry
   ) {
      ShapeDrawing.drawBlurShape(
         shapeDrawingEntry,
         true,
         value6,
         value7,
         value8,
         value9,
         value10,
         CornerRadii.uniform(topLeft),
         backgroundColor(),
         0.86F,
         UiTheme.withAlpha(UiTheme.lerpColor(-1, ThemeColors.count4, 0.55F), 0.6F)
      );
   }

   private static void drawPanel(float value6, float value7, float value8, float value9, float value10, CornerRadii cornerRadii) {
      ShapeDrawing.drawShape(value6, value7, value8, value9, value10, cornerRadii, ShapeDrawing.ShapeDrawingEntry.LOW, true);
      ShapeDrawing.drawLine(value6, value7, value8, value9, backgroundColor(), value10 * 0.45F, cornerRadii);
   }

   public static float slideOffset(float value6) {
      float value7 = value6 * value6;
      float value8 = value7 >= 1.0F ? 1.0F : 1.0F - (float)Math.pow(2.0, -10.0 * value7);
      return 7.0F * (1.0F - value8);
   }

   public static int accentSoft(float value6) {
      return UiTheme.withAlpha(UiTheme.lerpColor(ThemeColors.count4, -1, 0.68F), value6);
   }

   public static float rowHeight(float value6) {
      return value6 + 5.5F - 3.5F;
   }

   public static void drawPanelMiddle(float value6, float value7, float value8, float value9, float value10, float topLeft) {
      drawPanelBlur(value6, value7, value8, value9, value10, topLeft, ShapeDrawing.ShapeDrawingEntry.MIDDLE);
   }

   public static int backgroundColor() {
      return UiTheme.lerpColor(ThemeColors.count4, 0xFF0A0A0F, 0.94F);
   }

   public static void drawPanelUniform(float value6, float value7, float value8, float value9, float value10, float topLeft) {
      drawPanel(value6, value7, value8, value9, value10, CornerRadii.uniform(topLeft));
   }

   public static int textColor(float value6) {
      return UiTheme.withAlpha(UiTheme.lerpColor(ThemeColors.count4, -1, 0.92F), value6);
   }

   public static void drawHeaderPanel(float value6, float value7, float value8, float value9, float value10) {
      drawPanel(value6, value7, value8, value9, value10, cornerRadii2);
   }

   public static void drawRow(float x, float y, float w, float alpha, int barColor) {
      drawPanelBlur(x, y, w, 11.0F, alpha, 3.5F, ShapeDrawing.ShapeDrawingEntry.LOW);
      dev.wtfpolar.overlay.render.Render2D.drawRect2(x + 1.75F, y + 2.5F, 1.25F, 6.0F, 0.6F, UiTheme.withAlpha(barColor, alpha));
   }

   public static void drawRow(float x, float y, float w, float alpha, float active) {
      drawRow(x, y, w, alpha, UiTheme.lerpColor(0xFF55546A, ThemeColors.count4, Math.max(0.0F, Math.min(1.0F, active))));
   }

   public static float badgeWidth(String text) {
      return FontText.textWidth(FontFace.SEMI_BOLD, text, 5.5F) + 6.0F;
   }

   public static void drawBadge(float rightX, float y, String text, float alpha) {
      float w = badgeWidth(text);
      dev.wtfpolar.overlay.render.Render2D.drawRect2(rightX - w, y + 1.75F, w, 7.5F, 2.5F, accentColor(alpha * 0.22F));
      FontText.drawText(FontFace.SEMI_BOLD, text, rightX - w + 3.0F, y + 2.55F, 5.5F,
              UiTheme.withAlpha(UiTheme.lerpColor(-1, ThemeColors.count4, 0.35F), alpha));
   }

   public static float paddedWidth(float value6) {
      return value6 > 0.0F ? 4.0F + value6 + 4.0F : 0.0F;
   }

   public static float titleWidth(String text2) {
      return 16.0F + FontText.textWidth(FontFace.SEMI_BOLD, text2, 6.0F) + 4.0F;
   }

   public static void drawHeader(float value6, float value7, float value8, float value9, HudIcons hudIcons, String text2) {
      drawPanelBlur(value6, value7, value8, 13.0F, value9, 5.0F, ShapeDrawing.ShapeDrawingEntry.LOW);
      dev.wtfpolar.overlay.render.Render2D.drawRect2(value6 + 2.0F, value7 + 2.0F, 10.0F, 9.0F, 3.0F, accentColor(value9 * 0.22F));
      hudIcons.drawIcon(value6 + 3.5F, value7 + 3.0F, 7.0F, accentColor(value9));
      FontText.drawText(FontFace.SEMI_BOLD, text2, value6 + 16.0F, value7 + 6.5F - 3.65F, 6.0F, textColor(value9));
      dev.wtfpolar.overlay.render.Render2D.drawRect2(value6 + 5.0F, value7 + 12.1F, Math.max(0.0F, value8 - 10.0F), 0.7F, 0.35F,
              accentColor(value9 * 0.45F));
   }
}
