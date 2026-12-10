package dev.wtfpolar.overlay.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class MsdfTextRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final TextureSetup textureSetup2;
   private final ScreenRect screenRect2;
   private final boolean flag;
   private final float value;
   private final List<MsdfTextRenderState.MsdfTextRenderEntry> msdfTextRenderEntrys = new ArrayList<>(128);
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   @Override
   public TextureSetup textureSetup() {
      return this.textureSetup2;
   }

   @Override
   public RenderPipeline pipeline() {
      return this.flag ? MsdfTextRenderer.value3 : MsdfTextRenderer.value2;
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }

   private void include(float value4, float value5) {
      this.min2 = Math.min(this.min2, value4);
      this.min3 = Math.min(this.min3, value5);
      this.max2 = Math.max(this.max2, value4);
      this.max3 = Math.max(this.max3, value5);
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      if (this.flag) {
         for (MsdfTextRenderState.MsdfTextRenderEntry msdfTextRenderEntry : this.msdfTextRenderEntrys) {
            this.shimmerVertex(
               vertexConsumer,
               msdfTextRenderEntry.x0(),
               msdfTextRenderEntry.y0(),
               msdfTextRenderEntry.u0(),
               msdfTextRenderEntry.v0(),
               msdfTextRenderEntry.colorTopLeft(),
               msdfTextRenderEntry.v3()
            );
            this.shimmerVertex(
               vertexConsumer,
               msdfTextRenderEntry.x1(),
               msdfTextRenderEntry.y1(),
               msdfTextRenderEntry.u0(),
               msdfTextRenderEntry.v1(),
               msdfTextRenderEntry.colorBottomLeft(),
               msdfTextRenderEntry.v3()
            );
            this.shimmerVertex(
               vertexConsumer,
               msdfTextRenderEntry.x2(),
               msdfTextRenderEntry.y2(),
               msdfTextRenderEntry.u1(),
               msdfTextRenderEntry.v1(),
               msdfTextRenderEntry.colorBottomRight(),
               msdfTextRenderEntry.u3()
            );
            this.shimmerVertex(
               vertexConsumer,
               msdfTextRenderEntry.x3(),
               msdfTextRenderEntry.y3(),
               msdfTextRenderEntry.u1(),
               msdfTextRenderEntry.v0(),
               msdfTextRenderEntry.colorTopRight(),
               msdfTextRenderEntry.u3()
            );
         }
      } else {
         for (MsdfTextRenderState.MsdfTextRenderEntry msdfTextRenderEntry : this.msdfTextRenderEntrys) {
            this.vertex(vertexConsumer, msdfTextRenderEntry.x0(), msdfTextRenderEntry.y0(), msdfTextRenderEntry.u0(), msdfTextRenderEntry.v0(), msdfTextRenderEntry.colorTopLeft());
            this.vertex(vertexConsumer, msdfTextRenderEntry.x1(), msdfTextRenderEntry.y1(), msdfTextRenderEntry.u0(), msdfTextRenderEntry.v1(), msdfTextRenderEntry.colorBottomLeft());
            this.vertex(
               vertexConsumer,
               msdfTextRenderEntry.x2(),
               msdfTextRenderEntry.y2(),
               msdfTextRenderEntry.u1(),
               msdfTextRenderEntry.v1(),
               msdfTextRenderEntry.colorBottomRight()
            );
            this.vertex(
               vertexConsumer, msdfTextRenderEntry.x3(), msdfTextRenderEntry.y3(), msdfTextRenderEntry.u1(), msdfTextRenderEntry.v0(), msdfTextRenderEntry.colorTopRight()
            );
         }
      }
   }

   void addGlyph(
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
      float value11,
      int count,
      int count2,
      int count3,
      int count4,
      float value12,
      float value13,
      float value14,
      float value15,
      float value16
   ) {
      float value17 = value4;
      float value18 = value5;
      float value19 = value4;
      float value20 = value7;
      float value21 = value6;
      float value22 = value7;
      float value23 = value6;
      float value24 = value5;
      if (Math.abs(value14) >= 0.001F) {
         float toRadians2 = (float)Math.toRadians(value14);
         float value25 = (float)Math.sin(toRadians2);
         float value26 = (float)Math.cos(toRadians2);
         float[] floatArray = this.rotate(value17, value18, value15, value16, value25, value26);
         float[] floatArray2 = this.rotate(value19, value20, value15, value16, value25, value26);
         float[] floatArray3 = this.rotate(value21, value22, value15, value16, value25, value26);
         float[] floatArray4 = this.rotate(value23, value24, value15, value16, value25, value26);
         value17 = floatArray[0];
         value18 = floatArray[1];
         value19 = floatArray2[0];
         value20 = floatArray2[1];
         value21 = floatArray3[0];
         value22 = floatArray3[1];
         value23 = floatArray4[0];
         value24 = floatArray4[1];
      }

      this.msdfTextRenderEntrys
         .add(
            new MsdfTextRenderState.MsdfTextRenderEntry(
               value17,
               value18,
               value19,
               value20,
               value21,
               value22,
               value23,
               value24,
               value8,
               value9,
               value10,
               value11,
               count,
               count2,
               count3,
               count4,
               value12,
               value13
            )
         );
      this.include(value17, value18);
      this.include(value19, value20);
      this.include(value21, value22);
      this.include(value23, value24);
   }

   private void vertex(VertexConsumer vertexConsumer, float value4, float value5, float value6, float value7, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value4, value5).texture(value6, value7).color(count).lineWidth(this.value);
   }

   private float[] rotate(float value4, float value5, float value6, float value7, float value8, float value9) {
      float value10 = value4 - value6;
      float value11 = value5 - value7;
      return new float[]{
         value6 + value10 * value9 - value11 * value8, value7 + value10 * value8 + value11 * value9
      };
   }

   @Override
   public ScreenRect bounds() {
      if (this.msdfTextRenderEntrys.isEmpty()) {
         return new ScreenRect(0, 0, 1, 1);
      }

      int count = (int)Math.floor(this.min2);
      int count2 = (int)Math.floor(this.min3);
      int count3 = Math.max(1, (int)Math.ceil(this.max2 - this.min2));
      int count4 = Math.max(1, (int)Math.ceil(this.max3 - this.min3));
      ScreenRect screenRect = new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
      return this.screenRect2 == null ? screenRect : this.screenRect2.intersection(screenRect);
   }

   private void shimmerVertex(
      VertexConsumer vertexConsumer, float value4, float value5, float value6, float value7, int count, float value8
   ) {
      vertexConsumer.vertex(this.matrix3x2f2, value4, value5).texture(value6, value7).color(count).lineWidth(value8);
   }

   MsdfTextRenderState(Matrix3x2f matrix3x2f, TextureSetup textureSetup, ScreenRect screenRect, boolean flag2, float value4) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.textureSetup2 = textureSetup;
      this.screenRect2 = screenRect;
      this.flag = flag2;
      this.value = value4;
   }

   private record MsdfTextRenderEntry(
      float x0,
      float y0,
      float x1,
      float y1,
      float x2,
      float y2,
      float x3,
      float y3,
      float u0,
      float v0,
      float u1,
      float v1,
      int colorTopLeft,
      int colorTopRight,
      int colorBottomRight,
      int colorBottomLeft,
      float v3,
      float u3
   ) {
   }
}
