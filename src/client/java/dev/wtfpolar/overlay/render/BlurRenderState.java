package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.BlurDrawBatch;
import dev.wtfpolar.overlay.render.BlurDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class BlurRenderState implements SimpleGuiElementRenderState {
   private final BlurDrawData blurDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;
   private final BlurDrawBatch blurDrawBatch;

   @Override
   public TextureSetup textureSetup() {
      return this.blurDrawBatch.textureSetup4;
   }

   private void vertex(VertexConsumer vertexConsumer, float value, float value2, int count, int count2) {
      vertexConsumer.vertex(this.matrix3x2f2, value, value2).color(count).lineWidth(count2 + 1);
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = BatchedBlurRenderer.getInstance2().enqueue(this.blurDrawData, this.blurDrawBatch);
      if (count >= 0) {
         float x2 = this.blurDrawData.x();
         float y2 = this.blurDrawData.y();
         float x3 = this.blurDrawData.x() + this.blurDrawData.width();
         float y3 = this.blurDrawData.y() + this.blurDrawData.height();
         this.vertex(vertexConsumer, x2, y2, this.blurDrawData.colorTopLeft(), count);
         this.vertex(vertexConsumer, x2, y3, this.blurDrawData.colorBottomLeft(), count);
         this.vertex(vertexConsumer, x3, y3, this.blurDrawData.colorBottomRight(), count);
         this.vertex(vertexConsumer, x3, y2, this.blurDrawData.colorTopRight(), count);
      }
   }

   @Override
   public RenderPipeline pipeline() {
      return BatchedBlurRenderer.value8;
   }

   BlurRenderState(Matrix3x2f matrix3x2f, BlurDrawData initialBlurDrawData, ScreenRect screenRect, BlurDrawBatch initialBlurDrawBatch) {
      this.blurDrawData = initialBlurDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      this.blurDrawBatch = initialBlurDrawBatch;
      ScreenRect screenRect2 = new ScreenRect(
            Math.round(initialBlurDrawData.x()), Math.round(initialBlurDrawData.y()), Math.round(initialBlurDrawData.width()), Math.round(initialBlurDrawData.height())
         )
         .transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }
}
