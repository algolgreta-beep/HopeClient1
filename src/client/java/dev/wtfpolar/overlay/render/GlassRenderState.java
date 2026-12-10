package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.BlurDrawBatch;
import dev.wtfpolar.overlay.render.GlassDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class GlassRenderState implements SimpleGuiElementRenderState {
   private final GlassDrawData glassDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;
   private final BlurDrawBatch blurDrawBatch;

   @Override
   public TextureSetup textureSetup() {
      return this.blurDrawBatch.textureSetup4;
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   GlassRenderState(Matrix3x2f matrix3x2f, GlassDrawData initialGlassDrawData, ScreenRect screenRect, BlurDrawBatch initialBlurDrawBatch) {
      this.glassDrawData = initialGlassDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      this.blurDrawBatch = initialBlurDrawBatch;
      ScreenRect screenRect2 = new ScreenRect(
            Math.round(initialGlassDrawData.x()), Math.round(initialGlassDrawData.y()), Math.round(initialGlassDrawData.width()), Math.round(initialGlassDrawData.height())
         )
         .transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(this.glassDrawData.color()).lineWidth(count + 1);
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }

   @Override
   public RenderPipeline pipeline() {
      return GlassRenderer.value;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = GlassRenderer.getInstance().enqueue(this.glassDrawData, this.blurDrawBatch);
      if (count >= 0) {
         float x2 = this.glassDrawData.x();
         float y2 = this.glassDrawData.y();
         float x3 = this.glassDrawData.x() + this.glassDrawData.width();
         float y3 = this.glassDrawData.y() + this.glassDrawData.height();
         this.vertex(vertexConsumer, x2, y2, count);
         this.vertex(vertexConsumer, x2, y3, count);
         this.vertex(vertexConsumer, x3, y3, count);
         this.vertex(vertexConsumer, x3, y2, count);
      }
   }
}
