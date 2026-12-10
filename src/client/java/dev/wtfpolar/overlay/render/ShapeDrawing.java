package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.ui.hud.HudRenderContext;

import dev.wtfpolar.overlay.render.EasingTexture;

import dev.wtfpolar.overlay.util.Easings;
import dev.wtfpolar.overlay.render.RoundedShapeRenderer;
import dev.wtfpolar.overlay.render.PieShapeRenderer;
import dev.wtfpolar.overlay.render.TexturedShapeRenderer;
import dev.wtfpolar.overlay.render.GlassShapeRenderer;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.client.util.Window;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

public final class ShapeDrawing {
   public static void drawBlurredRect(
      ShapeDrawing.ShapeDrawingEntry shapeDrawingEntry,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      float value9,
      float value10
   ) {
      TextureSetup textureSetup = ShapeBlurManager.INSTANCE.getBlurTexture(shapeDrawingEntry.ordinal(), false, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
      if (textureSetup == null) {
         PieShapeRenderer.drawArcRing(
            getDrawContext(),
            null,
            currentMatrix(),
            value,
            value2,
            value3,
            value4,
            value5,
            value6,
            value7,
            value8,
            count,
            value10 * value9,
            1.0F
         );
      } else {
         PieShapeRenderer.drawArcRing(
            getDrawContext(),
            textureSetup,
            currentMatrix(),
            value,
            value2,
            value3,
            value4,
            value5,
            value6,
            value7,
            value8,
            count,
            value10,
            value9
         );
      }
   }

   public static int multiplyAlpha(int count, float value) {
      int count2 = Math.round((count >>> 24 & 0xFF) * MathHelper.clamp(value, 0.0F, 1.0F));
      return count2 << 24 | count & 16777215;
   }

   private static void drawShapeTransformed(
      Matrix3x2f matrix3x2f,
      float value,
      float value2,
      float value3,
      float value4,
      int count,
      float value5,
      float value6,
      CornerRadii cornerRadii,
      ShapeDrawing.ShapeDrawingEntry shapeDrawingEntry,
      boolean flag
   ) {
      TextureSetup textureSetup = blurTexture(matrix3x2f, value, value2, value3, value4, 0.0F, cornerRadii, shapeDrawingEntry, flag);
      if (textureSetup != null) {
         RoundedShapeRenderer.drawRounded(
            getDrawContext(),
            textureSetup,
            matrix3x2f,
            value,
            value2,
            value3,
            value4,
            0.0F,
            0.0F,
            1.0F,
            1.0F,
            cornerRadii,
            value5,
            -0.5F,
            0.5F,
            value6,
            count,
            count,
            3,
            flag
         );
      }
   }

   private static DrawContext getDrawContext() {
      return HudRenderContext.getDrawContext2();
   }

   public static void drawBlurredShape(
      ShapeDrawing.ShapeDrawingEntry shapeDrawingEntry,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      int count,
      float value8,
      float value9
   ) {
      TextureSetup textureSetup = ShapeBlurManager.INSTANCE.getBlurTexture(shapeDrawingEntry.ordinal(), false, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
      if (textureSetup == null) {
         PieShapeRenderer.drawPie(
            getDrawContext(),
            null,
            currentMatrix(),
            value,
            value2,
            value3,
            value4,
            value5,
            value6,
            value7,
            count,
            value9 * value8,
            1.0F
         );
      } else {
         PieShapeRenderer.drawPie(
            getDrawContext(),
            textureSetup,
            currentMatrix(),
            value,
            value2,
            value3,
            value4,
            value5,
            value6,
            value7,
            count,
            value9,
            value8
         );
      }
   }

   private ShapeDrawing() {
   }

   public static void drawShape(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      CornerRadii cornerRadii,
      ShapeDrawing.ShapeDrawingEntry shapeDrawingEntry,
      boolean flag
   ) {
      drawShapeTransformed(currentMatrix(), value, value2, value3, value4, -1, 0.0F, value5, cornerRadii, shapeDrawingEntry, flag);
   }

   public static void drawShadow(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      float value6,
      CornerRadii cornerRadii
   ) {
      TexturedShapeRenderer.drawShape(
         getDrawContext(),
         currentMatrix(),
         value - value5,
         value2 - value5,
         value3 + value5 * 2.0F,
         value4 + value5 * 2.0F,
         cornerRadii,
         value5,
         0.0F,
         value6,
         count,
         count,
         count,
         count,
         1
      );
   }

   public static void drawGradientShape(
      float value,
      float value2,
      float value3,
      float value4,
      int count,
      int count2,
      int count3,
      int count4,
      float value5,
      CornerRadii cornerRadii
   ) {
      TexturedShapeRenderer.drawShape(
         getDrawContext(),
         currentMatrix(),
         value,
         value2,
         value3,
         value4,
         cornerRadii,
         0.0F,
         0.0F,
         value5,
         count4,
         count3,
         count,
         count2,
         0
      );
   }

   private static float snapHalf(float value) {
      return Math.round(value * 2.0F) / 2.0F;
   }

   private static Matrix3x2f currentMatrix() {
      DrawContext drawContext = getDrawContext();
      return drawContext == null ? new Matrix3x2f() : new Matrix3x2f(GuiScale.guiMatrix(drawContext));
   }

   public static short encodeRadius(float value, boolean flag) {
      int count = MathHelper.clamp(Math.round(Math.max(0.0F, value) * 16.0F), 0, 32767);
      return (short)(flag ? -count : count);
   }

   public static void drawBlurShape(
      ShapeDrawing.ShapeDrawingEntry shapeDrawingEntry,
      boolean flag,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      CornerRadii cornerRadii,
      int count,
      float value6,
      int count2
   ) {
      value = snapHalf(value);
      value2 = snapHalf(value2);
      value3 = snapHalf(value3);
      value4 = snapHalf(value4);
      float maxRadius2 = cornerRadii.maxRadius() * 0.65F;
      float value7 = value5 * value5 * 0.8F;
      Matrix3x2f matrix3x2f = currentMatrix();
      if (!(maxRadius2 <= 0.0F) && !(value7 <= 5.0E-4F)) {
         TextureSetup textureSetup = blurTexture(matrix3x2f, value, value2, value3, value4, 0.0F, cornerRadii, shapeDrawingEntry, flag);
         TextureSetup textureSetup2 = EasingTexture.getTexture(Easings.EASE_IN_QUAD);
         if (textureSetup != null && textureSetup.texure0() != null && textureSetup2 != null) {
            TextureSetup textureSetup3 = TextureSetup.of(textureSetup.texure0(), textureSetup.sampler0(), textureSetup2.texure0(), textureSetup2.sampler0());
            float value8 = (count2 >>> 24 & 0xFF) / 255.0F * value7;
            GlassShapeRenderer.drawGlassShape(
               getDrawContext(),
               textureSetup3,
               matrix3x2f,
               value - maxRadius2,
               value2 - maxRadius2,
               value3 + maxRadius2 * 2.0F,
               value4 + maxRadius2 * 2.0F,
               cornerRadii,
               maxRadius2,
               count,
               value5,
               value6,
               count2,
               value8,
               flag
            );
         }
      } else {
         drawShapeTransformed(
            matrix3x2f, value, value2, value3, value4, count, value6, value5, cornerRadii, shapeDrawingEntry, flag
         );
      }
   }

   private static TextureSetup blurTexture(
      Matrix3x2f matrix3x2f,
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      CornerRadii cornerRadii,
      ShapeDrawing.ShapeDrawingEntry shapeDrawingEntry,
      boolean flag
   ) {
      float value6 = 0.0F;
      float value7 = 0.0F;
      float value8 = 0.0F;
      float value9 = 0.0F;
      float value10 = 0.0F;
      if (flag) {
         float value11 = value - value5;
         float value12 = value2 - value5;
         float value13 = value3 + value5 * 2.0F;
         float value14 = value4 + value5 * 2.0F;
         Vector2f vector2f = matrix3x2f.transformPosition(value11, value12, new Vector2f());
         Vector2f vector2f2 = matrix3x2f.transformPosition(value11 + value13, value12 + value14, new Vector2f());
         float value15 = Math.min(vector2f.x, vector2f2.x);
         float value16 = Math.min(vector2f.y, vector2f2.y);
         float value17 = Math.max(vector2f.x, vector2f2.x);
         float value18 = Math.max(vector2f.y, vector2f2.y);
         Window window = MinecraftClient.getInstance().getWindow();
         float scaleFactor = window.getScaleFactor();
         float scaledWidth = scaleFactor <= 0.0F ? window.getScaledWidth() : window.getFramebufferWidth() / scaleFactor;
         float scaledHeight = scaleFactor <= 0.0F ? window.getScaledHeight() : window.getFramebufferHeight() / scaleFactor;
         value6 = value15 / scaledWidth;
         value8 = value17 / scaledWidth;
         value7 = 1.0F - value18 / scaledHeight;
         value9 = 1.0F - value16 / scaledHeight;
         value10 = cornerRadii.maxRadius() * scaleFactor * matrix3x2f.m00();
      }

      return ShapeBlurManager.INSTANCE.getBlurTexture(shapeDrawingEntry.ordinal(), flag, value6, value7, value8, value9, value10);
   }

   public static ScreenRect transformRect(Matrix3x2f matrix3x2f, ScreenRect screenRect, float value, float value2, float value3, float value4) {
      ScreenRect screenRect2 = new ScreenRect(
            Math.round(value), Math.round(value2), Math.max(1, Math.round(value3)), Math.max(1, Math.round(value4))
         )
         .transformEachVertex(matrix3x2f);
      return screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   public static void drawPie(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      int count,
      float value8
   ) {
      PieShapeRenderer.drawPie(
         getDrawContext(),
         null,
         currentMatrix(),
         value,
         value2,
         value3,
         value4,
         value5,
         value6,
         value7,
         count,
         value8,
         1.0F
      );
   }

   public static void drawLine(
      float value, float value2, float value3, float value4, int count, float value5, CornerRadii cornerRadii
   ) {
      TexturedShapeRenderer.drawShape(
         getDrawContext(),
         currentMatrix(),
         value,
         value2,
         value3,
         value4,
         cornerRadii,
         0.0F,
         0.0F,
         value5,
         count,
         count,
         count,
         count,
         0
      );
   }

   public static void drawShapeOutline(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      float value6,
      CornerRadii cornerRadii
   ) {
      TexturedShapeRenderer.drawShape(
         getDrawContext(),
         currentMatrix(),
         value,
         value2,
         value3,
         value4,
         cornerRadii,
         0.0F,
         value5,
         value6,
         count,
         count,
         count,
         count,
         4
      );
   }

   public enum ShapeDrawingEntry {
      LOW,
      MIDDLE,
      MAX;
   }
}
