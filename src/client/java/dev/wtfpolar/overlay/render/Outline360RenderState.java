package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.Outline360DrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class Outline360RenderState implements SimpleGuiElementRenderState {
   private final Outline360DrawData outline360DrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect;

   Outline360RenderState(Matrix3x2f matrix3x2f, Outline360DrawData initialOutline360DrawData) {
      this.outline360DrawData = initialOutline360DrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect = new ScreenRect(
            Math.round(initialOutline360DrawData.x()), Math.round(initialOutline360DrawData.y()), Math.round(initialOutline360DrawData.width()), Math.round(initialOutline360DrawData.height())
         )
         .transformEachVertex(this.matrix3x2f2);
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(count, count2, 255, 255).lineWidth(count3 + 1);
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = Outline360Renderer.getInstance().enqueue(this.outline360DrawData);
      if (count >= 0) {
         float x2 = this.outline360DrawData.x();
         float y2 = this.outline360DrawData.y();
         float x3 = this.outline360DrawData.x() + this.outline360DrawData.width();
         float y3 = this.outline360DrawData.y() + this.outline360DrawData.height();
         this.vertex(vertexConsumer, x2, y2, 0, 0, count);
         this.vertex(vertexConsumer, x2, y3, 0, 255, count);
         this.vertex(vertexConsumer, x3, y3, 255, 255, count);
         this.vertex(vertexConsumer, x3, y2, 255, 0, count);
      }
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect;
   }

   @Override
   public RenderPipeline pipeline() {
      return Outline360Renderer.value;
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   @Override
   public ScreenRect scissorArea() {
      return null;
   }
}
