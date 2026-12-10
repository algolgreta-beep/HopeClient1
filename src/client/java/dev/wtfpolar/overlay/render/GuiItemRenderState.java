package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.util.GuiScale;
import dev.wtfpolar.overlay.render.ItemGeometryQuad;
import dev.wtfpolar.overlay.util.TextureBinding;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class GuiItemRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final TextureBinding textureBinding;
   private float[] values = new float[256];
   private int[] ints = new int[16];
   private float[] values2 = new float[16];
   private ScreenRect screenRect2;
   private int count;
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      for (int index = 0; index < this.count; index++) {
         int count2 = ItemRenderer.getInstance2().pushAlpha(this.values2[index]);
         if (count2 >= 0) {
            int count3 = index * 16;
            int count4 = this.ints[index];
            this.vertex(
               vertexConsumer,
               this.values[count3],
               this.values[count3 + 1],
               this.values[count3 + 2],
               this.values[count3 + 3],
               count4,
               count2
            );
            this.vertex(
               vertexConsumer,
               this.values[count3 + 4],
               this.values[count3 + 5],
               this.values[count3 + 6],
               this.values[count3 + 7],
               count4,
               count2
            );
            this.vertex(
               vertexConsumer,
               this.values[count3 + 8],
               this.values[count3 + 9],
               this.values[count3 + 10],
               this.values[count3 + 11],
               count4,
               count2
            );
            this.vertex(
               vertexConsumer,
               this.values[count3 + 12],
               this.values[count3 + 13],
               this.values[count3 + 14],
               this.values[count3 + 15],
               count4,
               count2
            );
         }
      }
   }

   private void ensureCapacity(int count2) {
      if (count2 > this.ints.length) {
         int count3 = Math.max(count2, this.ints.length * 2);
         float[] floatArray = new float[count3 * 16];
         int[] intArray = new int[count3];
         float[] floatArray2 = new float[count3];
         System.arraycopy(this.values, 0, floatArray, 0, this.count * 16);
         System.arraycopy(this.ints, 0, intArray, 0, this.count);
         System.arraycopy(this.values2, 0, floatArray2, 0, this.count);
         this.values = floatArray;
         this.ints = intArray;
         this.values2 = floatArray2;
      }
   }

   private void vertex(VertexConsumer vertexConsumer, float value, float value3, float value4, float value5, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value, value3).texture(value4, value5).color(count2).lineWidth(count3 + 1);
   }

   GuiItemRenderState(Matrix3x2f matrix3x2f, TextureBinding initialTextureBinding, ScreenRect screenRect) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.textureBinding = initialTextureBinding;
      this.screenRect2 = screenRect;
   }

   void add(ItemGeometryQuad itemGeometryQuad, float value, float value3, float value4, int count2, float value5) {
      this.ensureCapacity(this.count + 1);
      int count3 = this.count * 16;
      float x02 = value + itemGeometryQuad.x0() * value4;
      float y02 = value3 + itemGeometryQuad.y0() * value4;
      float x12 = value + itemGeometryQuad.x1() * value4;
      float y12 = value3 + itemGeometryQuad.y1() * value4;
      float value6 = value + itemGeometryQuad.x2() * value4;
      float value7 = value3 + itemGeometryQuad.y2() * value4;
      float value8 = value + itemGeometryQuad.x3() * value4;
      float value9 = value3 + itemGeometryQuad.y3() * value4;
      this.values[count3] = x02;
      this.values[count3 + 1] = y02;
      this.values[count3 + 2] = itemGeometryQuad.u0();
      this.values[count3 + 3] = itemGeometryQuad.v0();
      this.values[count3 + 4] = x12;
      this.values[count3 + 5] = y12;
      this.values[count3 + 6] = itemGeometryQuad.u1();
      this.values[count3 + 7] = itemGeometryQuad.v1();
      this.values[count3 + 8] = value6;
      this.values[count3 + 9] = value7;
      this.values[count3 + 10] = itemGeometryQuad.u2();
      this.values[count3 + 11] = itemGeometryQuad.v2();
      this.values[count3 + 12] = value8;
      this.values[count3 + 13] = value9;
      this.values[count3 + 14] = itemGeometryQuad.u3();
      this.values[count3 + 15] = itemGeometryQuad.v3();
      this.ints[this.count] = count2;
      this.values2[this.count] = value5;
      this.count++;
      this.include(x02, y02);
      this.include(x12, y12);
      this.include(value6, value7);
      this.include(value8, value9);
   }

   @Override
   public ScreenRect bounds() {
      if (this.count == 0) {
         return new ScreenRect(0, 0, 1, 1);
      }

      int count2 = (int)Math.floor(this.min2);
      int count3 = (int)Math.floor(this.min3);
      int count4 = Math.max(1, (int)Math.ceil(this.max2 - this.min2));
      int count5 = Math.max(1, (int)Math.ceil(this.max3 - this.min3));
      return new ScreenRect(count2, count3, count4, count5).transformEachVertex(this.matrix3x2f2);
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }

   @Override
   public TextureSetup textureSetup() {
      return this.matrix3x2f2.m00() * GuiScale.windowScale() < GuiScale.baseScale()
         ? this.textureBinding.linearSetup()
         : this.textureBinding.setup();
   }

   @Override
   public RenderPipeline pipeline() {
      return ItemRenderer.value2;
   }

   private void include(float value, float value3) {
      this.min2 = Math.min(this.min2, value);
      this.min3 = Math.min(this.min3, value3);
      this.max2 = Math.max(this.max2, value);
      this.max3 = Math.max(this.max3, value3);
   }
}
