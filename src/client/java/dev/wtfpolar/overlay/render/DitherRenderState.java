package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.DitherDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class DitherRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect2;
   private final List<DitherDrawData> ditherDrawDatas = new ArrayList<>(4);
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   void add(DitherDrawData ditherDrawData) {
      this.ditherDrawDatas.add(ditherDrawData);
      this.min2 = Math.min(this.min2, ditherDrawData.x());
      this.min3 = Math.min(this.min3, ditherDrawData.y());
      this.max2 = Math.max(this.max2, ditherDrawData.x() + ditherDrawData.width());
      this.max3 = Math.max(this.max3, ditherDrawData.y() + ditherDrawData.height());
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      for (DitherDrawData ditherDrawData : this.ditherDrawDatas) {
         int count = DitherRenderer.getInstance().enqueue(ditherDrawData);
         if (count >= 0) {
            float x2 = ditherDrawData.x();
            float y2 = ditherDrawData.y();
            float x3 = ditherDrawData.x() + ditherDrawData.width();
            float y3 = ditherDrawData.y() + ditherDrawData.height();
            int color2 = ditherDrawData.color();
            this.vertex(vertexConsumer, x2, y2, 0.0F, 0.0F, color2, count);
            this.vertex(vertexConsumer, x2, y3, 0.0F, 1.0F, color2, count);
            this.vertex(vertexConsumer, x3, y3, 1.0F, 1.0F, color2, count);
            this.vertex(vertexConsumer, x3, y2, 1.0F, 0.0F, color2, count);
         }
      }
   }

   @Override
   public ScreenRect bounds() {
      if (this.screenRect2 != null) {
         return this.screenRect2;
      }

      if (this.ditherDrawDatas.isEmpty()) {
         return new ScreenRect(0, 0, 1, 1);
      }

      int count = (int)Math.floor(this.min2);
      int count2 = (int)Math.floor(this.min3);
      int count3 = Math.max(1, (int)Math.ceil(this.max2 - this.min2));
      int count4 = Math.max(1, (int)Math.ceil(this.max3 - this.min3));
      return new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
   }

   DitherRenderState(Matrix3x2f matrix3x2f, ScreenRect screenRect) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect2 = screenRect;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, float value4, float value5, int count, int count2) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).texture(value4, value5).color(count).lineWidth(count2 + 1);
   }

   @Override
   public RenderPipeline pipeline() {
      return DitherRenderer.value;
   }
}
