package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.ShapePipelines;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;
import org.joml.Vector2f;

public final class PieShapeRenderer {
   public static void drawArcRing(
      DrawContext drawContext,
      TextureSetup newTextureSetup,
      Matrix3x2f matrix3x2f,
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
      if (drawContext != null && !(value9 <= 5.0E-4F)) {
         List<Vector2f> list = buildArc(value3, value4, value6, value7, value8);
         if (list != null) {
            float toRadians2 = (float)Math.toRadians(value5 + value6 / 2.0F);
            float value11 = (float)Math.cos(toRadians2);
            float value12 = (float)Math.sin(toRadians2);
            float value13 = 0.0F;
            float value14 = 0.0F;

            for (Vector2f vector2f : list) {
               vector2f.set(
                  value + vector2f.x * value11 - vector2f.y * value12,
                  value2 + vector2f.x * value12 + vector2f.y * value11
               );
               value13 += vector2f.x / list.size();
               value14 += vector2f.y / list.size();
            }

            ScreenRect screenRect = ScissorStack.getPeek();
            ScreenRect screenRect2 = ShapeDrawing.transformRect(
               matrix3x2f,
               screenRect,
               value - value4 - 2.0F,
               value2 - value4 - 2.0F,
               value4 * 2.0F + 4.0F,
               value4 * 2.0F + 4.0F
            );
            if (screenRect2 != null) {
               boolean flag = newTextureSetup != null;
               ((DrawContextMixin)drawContext)
                  .getGuiRenderState()
                  .addSimpleElement(
                     new PieShapeRenderer.PieShapeEntry(
                        flag ? newTextureSetup : TextureSetup.empty(),
                        new Matrix3x2f(matrix3x2f),
                        list,
                        value13,
                        value14,
                        ShapeDrawing.multiplyAlpha(count, value9),
                        value10,
                        flag,
                        screenRect,
                        screenRect2
                     )
                  );
            }
         }
      }
   }

   private static List<Vector2f> buildArcRing(
      float value, float value2, float value3, float value4, float value5, float value6, float value7
   ) {
      if (!(value3 <= 0.0F) && !(Math.abs(value5) < 0.01F)) {
         if (value5 < 0.0F) {
            value4 += value5;
            value5 = -value5;
         }

         List<Vector2f> list = buildPie(value3, value5, value6, value7);
         if (list == null) {
            return null;
         }

         float toRadians2 = (float)Math.toRadians(value4 + value5 / 2.0F);
         float value8 = (float)Math.cos(toRadians2);
         float value9 = (float)Math.sin(toRadians2);

         for (Vector2f vector2f : list) {
            vector2f.set(
               value + vector2f.x * value8 - vector2f.y * value9,
               value2 + vector2f.x * value9 + vector2f.y * value8
            );
         }

         return list;
      } else {
         return null;
      }
   }

   private static List<Vector2f> buildArc(float value, float value2, float value3, float value4, float value5) {
      float toRadians2 = (float)Math.toRadians(Math.abs(value3)) / 2.0F;
      float value6 = Math.max(0.5F, Math.min(value5, (value2 - value) * 0.45F));
      float value7 = Math.max(0.0F, value4) / 2.0F + value6;
      float value8 = value2 - value6;
      float value9 = value + value6;
      if (!(value9 <= value7) && !(value8 <= value9)) {
         float asin2 = toRadians2 - (float)Math.asin(value7 / value8);
         float asin3 = toRadians2 - (float)Math.asin(value7 / value9);
         if (!(asin2 <= 0.0F) && !(asin3 <= 0.0F)) {
            List<Vector2f> arrayList = new ArrayList<>();
            int count = Math.max(2, Math.round((float)Math.toDegrees(asin2 * 2.0F) / 3.0F));

            for (int index = 0; index <= count; index++) {
               float value10 = -asin2 + asin2 * 2.0F * index / count;
               arrayList.add(new Vector2f(value8 * (float)Math.cos(value10), value8 * (float)Math.sin(value10)));
            }

            int count2 = Math.max(2, Math.round((float)Math.toDegrees(asin3 * 2.0F) / 3.0F));

            for (int index2 = 0; index2 <= count2; index2++) {
               float value11 = asin3 - asin3 * 2.0F * index2 / count2;
               arrayList.add(new Vector2f(value9 * (float)Math.cos(value11), value9 * (float)Math.sin(value11)));
            }

            return insetPolygon(arrayList, value6);
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private static float segmentDistance(Vector2f vector2f, Vector2f vector2f2, float value, float value2) {
      float value3 = vector2f2.x - vector2f.x;
      float value4 = vector2f2.y - vector2f.y;
      float value5 = value4;
      float value6 = -value3;
      float value7 = (vector2f.x + vector2f2.x) / 2.0F - value;
      float value8 = (vector2f.y + vector2f2.y) / 2.0F - value2;
      if (value5 * value7 + value6 * value8 < 0.0F) {
         value5 = -value5;
         value6 = -value6;
      }

      return (float)Math.atan2(value6, value5);
   }

   public static void drawPie(
      DrawContext drawContext,
      TextureSetup newTextureSetup,
      Matrix3x2f matrix3x2f,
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
      if (drawContext != null && !(value8 <= 5.0E-4F)) {
         List<Vector2f> list = buildArcRing(value, value2, value3, value4, value5, value6, value7);
         if (list != null) {
            ScreenRect screenRect = ScissorStack.getPeek();
            ScreenRect screenRect2 = ShapeDrawing.transformRect(
               matrix3x2f,
               screenRect,
               value - value3 - 2.0F,
               value2 - value3 - 2.0F,
               value3 * 2.0F + 4.0F,
               value3 * 2.0F + 4.0F
            );
            if (screenRect2 != null) {
               float value10 = 0.0F;
               float value11 = 0.0F;

               for (Vector2f vector2f : list) {
                  value10 += vector2f.x / list.size();
                  value11 += vector2f.y / list.size();
               }

               boolean flag = newTextureSetup != null;
               ((DrawContextMixin)drawContext)
                  .getGuiRenderState()
                  .addSimpleElement(
                     new PieShapeRenderer.PieShapeEntry(
                        flag ? newTextureSetup : TextureSetup.empty(),
                        new Matrix3x2f(matrix3x2f),
                        list,
                        value10,
                        value11,
                        ShapeDrawing.multiplyAlpha(count, value8),
                        value9,
                        flag,
                        screenRect,
                        screenRect2
                     )
                  );
            }
         }
      }
   }

   private static List<Vector2f> buildPie(float value, float value2, float value3, float value4) {
      float toRadians2 = (float)Math.toRadians(value2) / 2.0F;
      float value5 = (float)Math.sin(toRadians2);
      if (value5 < 1.0E-4F) {
         return null;
      }

      float value6 = Math.max(0.0F, value3) / 2.0F;
      float value7 = Math.max(0.5F, Math.min(value4, (value - value6) * 0.45F));
      float value8 = value6 + value7;
      float value9 = value - value7;
      float value10 = value8 / value5;
      if (!(value9 <= 0.0F) && !(value10 >= value9)) {
         float value11 = (float)Math.cos(toRadians2);
         float value12 = (float)Math.sin(toRadians2);
         float value13 = value10 * value11;
         float value14 = -value13
            + (float)Math.sqrt(Math.max(0.0F, value13 * value13 - value10 * value10 + value9 * value9));
         float atan22 = (float)Math.atan2(value12 * value14, value10 + value11 * value14);
         if (atan22 <= 0.0F) {
            return null;
         }

         List<Vector2f> arrayList = new ArrayList<>();
         arrayList.add(new Vector2f(value10, 0.0F));
         int count = Math.max(2, Math.round((float)Math.toDegrees(atan22 * 2.0F) / 4.0F));

         for (int index = 0; index <= count; index++) {
            float value15 = -atan22 + atan22 * 2.0F * index / count;
            arrayList.add(new Vector2f(value9 * (float)Math.cos(value15), value9 * (float)Math.sin(value15)));
         }

         return insetPolygon(arrayList, value7);
      } else {
         return null;
      }
   }

   private static List<Vector2f> insetPolygon(List<Vector2f> list, float value) {
      int size2 = list.size();
      float value2 = 0.0F;
      float value3 = 0.0F;

      for (Vector2f vector2f : list) {
         value2 += vector2f.x / size2;
         value3 += vector2f.y / size2;
      }

      List<Vector2f> arrayList = new ArrayList<>();

      for (int index = 0; index < size2; index++) {
         Vector2f vector2f2 = list.get((index - 1 + size2) % size2);
         Vector2f vector2f3 = list.get(index);
         Vector2f vector2f4 = list.get((index + 1) % size2);
         float value4 = segmentDistance(vector2f2, vector2f3, value2, value3);
         float value5 = segmentDistance(vector2f3, vector2f4, value2, value3);
         float value6 = value5 - value4;

         while (value6 <= (float) -Math.PI) {
            value6 += (float) (Math.PI * 2);
         }

         while (value6 > (float) Math.PI) {
            value6 -= (float) (Math.PI * 2);
         }

         int count = Math.max(1, Math.round(Math.abs(value6) / 0.2F));

         for (int index2 = 0; index2 <= count; index2++) {
            float value7 = value4 + value6 * index2 / count;
            arrayList.add(
               new Vector2f(vector2f3.x + (float)Math.cos(value7) * value, vector2f3.y + (float)Math.sin(value7) * value)
            );
         }
      }

      return arrayList;
   }

   private PieShapeRenderer() {
   }

   record PieShapeEntry(
      TextureSetup textureSetup,
      Matrix3x2f pose,
      List<Vector2f> shape,
      float anchorX,
      float anchorY,
      int color,
      float tintMix,
      boolean blur,
      ScreenRect scissorArea,
      ScreenRect bounds
   ) implements SimpleGuiElementRenderState {
      @Override
      public RenderPipeline pipeline() {
         return this.blur ? ShapePipelines.PIE_BLUR : ShapePipelines.PIE;
      }

      @Override
      public void setupVertices(VertexConsumer vertexConsumer) {
         int size2 = this.shape.size();

         for (int index = 0; index < size2; index++) {
            Vector2f vector2f = this.shape.get(index);
            Vector2f vector2f2 = this.shape.get((index + 1) % size2);
            this.emit(vertexConsumer, this.anchorX, this.anchorY, 0.0F);
            this.emit(vertexConsumer, this.anchorX, this.anchorY, 0.0F);
            this.emit(vertexConsumer, vector2f2.x, vector2f2.y, 1.0F);
            this.emit(vertexConsumer, vector2f.x, vector2f.y, 1.0F);
         }
      }

      private void emit(VertexConsumer vertexConsumer, float value, float value2, float value3) {
         vertexConsumer.vertex(this.pose, value, value2)
            .color(this.color)
            .texture(value3, 0.0F)
            .overlay(0, 0)
            .light(0, 0)
            .normal(0.0F, 0.0F, 0.0F)
            .lineWidth(this.tintMix);
      }
   }
}
