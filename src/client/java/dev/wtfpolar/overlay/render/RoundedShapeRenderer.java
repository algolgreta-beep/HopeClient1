package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.CornerRadii;
import dev.wtfpolar.overlay.render.ShapePipelines;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;

public final class RoundedShapeRenderer {
   static final int count = 2;
   static final int count2 = 3;
   static final int count3 = 6;

   private RoundedShapeRenderer() {
   }

   private static float cornerSign(int returnValue) {
      if (returnValue == 6) {
         return 1.0F;
      } else {
         return returnValue == 3 ? 0.0F : -1.0F;
      }
   }

   public static void drawRounded(
      DrawContext drawContext,
      TextureSetup newTextureSetup,
      Matrix3x2f matrix3x2f,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      CornerRadii cornerRadii,
      float value10,
      float value11,
      float value12,
      float value13,
      int count4,
      int count5,
      int count6,
      boolean flag
   ) {
      if (drawContext != null && newTextureSetup != null && !(value4 <= 0.0F) && !(value5 <= 0.0F) && !(value13 <= 5.0E-4F)) {
         float instance = MinecraftClient.getInstance().getWindow().getScaleFactor() * matrix3x2f.m00();
         float value14 = count6 != 6 && count6 != 3 ? value10 * instance : value10;
         ScreenRect screenRect = ScissorStack.getPeek();
         ScreenRect screenRect2 = ShapeDrawing.transformRect(matrix3x2f, screenRect, value2, value3, value4, value5);
         if (screenRect2 != null) {
            int count7 = ShapeDrawing.multiplyAlpha(count4, value13);
            int count8 = ShapeDrawing.multiplyAlpha(count5, value13);
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(
                  new RoundedShapeRenderer.RoundedShapeEntry(
                     newTextureSetup,
                     new Matrix3x2f(matrix3x2f),
                     value2,
                     value3,
                     value2 + value4,
                     value3 + value5,
                     value6,
                     value7,
                     value8,
                     value9,
                     count7,
                     count8,
                     ShapeDrawing.encodeRadius(cornerRadii.getTopLeft() * instance, cornerRadii.isRelative()),
                     ShapeDrawing.encodeRadius(cornerRadii.getTopRight() * instance, cornerRadii.isRelative()),
                     ShapeDrawing.encodeRadius(cornerRadii.getBottomRight() * instance, cornerRadii.isRelative()),
                     ShapeDrawing.encodeRadius(cornerRadii.getBottomLeft() * instance, cornerRadii.isRelative()),
                     value14,
                     MathHelper.clamp(value11, -1.0F, 1.0F),
                     MathHelper.clamp(value12, -1.0F, 1.0F),
                     cornerSign(count6),
                     flag && count6 == 3,
                     screenRect,
                     screenRect2
                  )
               );
         }
      }
   }

   record RoundedShapeEntry(
      TextureSetup textureSetup,
      Matrix3x2f pose,
      float x1,
      float y1,
      float x2,
      float y2,
      float u1,
      float v1,
      float u2,
      float v2,
      int colorLeft,
      int colorRight,
      short rBR,
      short rTR,
      short rBL,
      short rTL,
      float value,
      float smoothStart,
      float smoothEnd,
      float typeSignal,
      boolean include2DBlur,
      ScreenRect scissorArea,
      ScreenRect bounds
   ) implements SimpleGuiElementRenderState {
      @Override
      public void setupVertices(VertexConsumer vertexConsumer) {
         this.emit(vertexConsumer, this.x1, this.y1, this.u1, this.v1, this.colorLeft);
         this.emit(vertexConsumer, this.x1, this.y2, this.u1, this.v2, this.colorLeft);
         this.emit(vertexConsumer, this.x2, this.y2, this.u2, this.v2, this.colorRight);
         this.emit(vertexConsumer, this.x2, this.y1, this.u2, this.v1, this.colorRight);
      }

      private void emit(VertexConsumer vertexConsumer, float value2, float value3, float value4, float value5, int count4) {
         vertexConsumer.vertex(this.pose, value2, value3)
            .color(count4)
            .texture(value4, value5)
            .overlay(this.rBR, this.rTR)
            .light(this.rBL, this.rTL)
            .normal(this.typeSignal, this.smoothStart, this.smoothEnd)
            .lineWidth(this.value);
      }

      @Override
      public RenderPipeline pipeline() {
         return this.include2DBlur ? ShapePipelines.TEXTURED_BLUR : ShapePipelines.TEXTURED;
      }
   }
}
