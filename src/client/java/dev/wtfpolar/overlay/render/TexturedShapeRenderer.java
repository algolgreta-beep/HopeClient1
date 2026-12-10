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
import org.joml.Matrix3x2f;

public final class TexturedShapeRenderer {
   static final int count = 0;
   static final int count2 = 1;
   static final int count3 = 2;
   static final int count4 = 3;
   static final int count5 = 4;
   static final int count6 = 5;

   public static void drawShape(
      DrawContext drawContext,
      Matrix3x2f matrix3x2f,
      float value,
      float value2,
      float value3,
      float value4,
      CornerRadii cornerRadii,
      float value5,
      float value6,
      float value7,
      int count7,
      int count8,
      int count9,
      int count10,
      int count11
   ) {
      if (drawContext != null && !(value3 <= 0.0F) && !(value4 <= 0.0F) && !(value7 <= 5.0E-4F)) {
         float value8 = count11 != 4 && count11 != 5 ? value5 : value6;
         float instance = MinecraftClient.getInstance().getWindow().getScaleFactor() * matrix3x2f.m00();
         float value9 = 0.0F;
         if (count11 == 5) {
            value9 = value6 * 0.5F + 1.0F / Math.max(instance, 1.0E-4F);
            value -= value9;
            value2 -= value9;
            value3 += value9 * 2.0F;
            value4 += value9 * 2.0F;
         }

         ScreenRect screenRect = ScissorStack.getPeek();
         ScreenRect screenRect2 = ShapeDrawing.transformRect(matrix3x2f, screenRect, value, value2, value3, value4);
         if (screenRect2 != null) {
            int count12 = ShapeDrawing.multiplyAlpha(count7, value7);
            int count13 = ShapeDrawing.multiplyAlpha(count8, value7);
            int count14 = ShapeDrawing.multiplyAlpha(count9, value7);
            int count15 = ShapeDrawing.multiplyAlpha(count10, value7);
            short s = ShapeDrawing.encodeRadius(
               (cornerRadii.getTopLeft() + (cornerRadii.getTopLeft() > 0.0F ? value9 : 0.0F)) * instance, cornerRadii.isRelative()
            );
            short s2 = ShapeDrawing.encodeRadius(
               (cornerRadii.getTopRight() + (cornerRadii.getTopRight() > 0.0F ? value9 : 0.0F)) * instance, cornerRadii.isRelative()
            );
            short s3 = ShapeDrawing.encodeRadius(
               (cornerRadii.getBottomRight() + (cornerRadii.getBottomRight() > 0.0F ? value9 : 0.0F)) * instance, cornerRadii.isRelative()
            );
            short s4 = ShapeDrawing.encodeRadius(
               (cornerRadii.getBottomLeft() + (cornerRadii.getBottomLeft() > 0.0F ? value9 : 0.0F)) * instance, cornerRadii.isRelative()
            );
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(
                  new TexturedShapeRenderer.TexturedShapeEntry(
                     new Matrix3x2f(matrix3x2f),
                     value,
                     value2,
                     value + value3,
                     value2 + value4,
                     count12,
                     count13,
                     count14,
                     count15,
                     s,
                     s2,
                     s3,
                     s4,
                     value8 * instance,
                     modeValue(count11),
                     screenRect,
                     screenRect2
                  )
               );
         }
      }
   }

   private TexturedShapeRenderer() {
   }

   private static float modeValue(int count7) {
      return switch (count7) {
         case 1 -> 0.0F;
         case 2 -> -0.5F;
         case 3 -> 0.25F;
         case 4 -> 1.0F;
         case 5 -> 2.0F;
         default -> -1.0F;
      };
   }

   record TexturedShapeEntry(
      Matrix3x2f pose,
      float x1,
      float y1,
      float x2,
      float y2,
      int colorTopLeft,
      int colorBottomLeft,
      int colorBottomRight,
      int colorTopRight,
      short rBR,
      short rTR,
      short rBL,
      short rTL,
      float param,
      float typeSignal,
      ScreenRect scissorArea,
      ScreenRect bounds
   ) implements SimpleGuiElementRenderState {
      @Override
      public RenderPipeline pipeline() {
         return ShapePipelines.ROUNDED;
      }

      private void emit(VertexConsumer vertexConsumer, float value, float value2, float value3, float value4, int count7) {
         vertexConsumer.vertex(this.pose, value, value2)
            .color(count7)
            .texture(value3, value4)
            .overlay(this.rBR, this.rTR)
            .light(this.rBL, this.rTL)
            .normal(this.typeSignal, 0.0F, 0.0F)
            .lineWidth(this.param);
      }

      @Override
      public void setupVertices(VertexConsumer vertexConsumer) {
         this.emit(vertexConsumer, this.x1, this.y1, 0.0F, 0.0F, this.colorTopLeft);
         this.emit(vertexConsumer, this.x1, this.y2, 0.0F, 1.0F, this.colorBottomLeft);
         this.emit(vertexConsumer, this.x2, this.y2, 1.0F, 1.0F, this.colorBottomRight);
         this.emit(vertexConsumer, this.x2, this.y1, 1.0F, 0.0F, this.colorTopRight);
      }

      @Override
      public TextureSetup textureSetup() {
         return TextureSetup.empty();
      }
   }
}
