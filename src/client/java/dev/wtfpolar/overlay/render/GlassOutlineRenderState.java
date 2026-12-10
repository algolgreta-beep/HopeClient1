package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.BlurDrawBatch;
import dev.wtfpolar.overlay.render.GlassOutlineDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class GlassOutlineRenderState implements SimpleGuiElementRenderState {
   private final GlassOutlineDrawData glassOutlineDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;
   private final BlurDrawBatch blurDrawBatch;

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(count, count2, 255, 255).lineWidth(count3 + 1);
   }

   @Override
   public TextureSetup textureSetup() {
      return this.blurDrawBatch.textureSetup4;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = OutlineGlassRenderer.getInstance().enqueue(this.glassOutlineDrawData, this.blurDrawBatch);
      if (count >= 0) {
         float x2 = this.glassOutlineDrawData.x();
         float y2 = this.glassOutlineDrawData.y();
         float x3 = this.glassOutlineDrawData.x() + this.glassOutlineDrawData.width();
         float y3 = this.glassOutlineDrawData.y() + this.glassOutlineDrawData.height();
         this.vertex(vertexConsumer, x2, y2, 0, 0, count);
         this.vertex(vertexConsumer, x2, y3, 0, 255, count);
         this.vertex(vertexConsumer, x3, y3, 255, 255, count);
         this.vertex(vertexConsumer, x3, y2, 255, 0, count);
      }
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }

   GlassOutlineRenderState(Matrix3x2f matrix3x2f, GlassOutlineDrawData initialGlassOutlineDrawData, ScreenRect screenRect, BlurDrawBatch initialBlurDrawBatch) {
      this.glassOutlineDrawData = initialGlassOutlineDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      this.blurDrawBatch = initialBlurDrawBatch;
      ScreenRect screenRect2 = new ScreenRect(
            Math.round(initialGlassOutlineDrawData.x()), Math.round(initialGlassOutlineDrawData.y()), Math.round(initialGlassOutlineDrawData.width()), Math.round(initialGlassOutlineDrawData.height())
         )
         .transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public RenderPipeline pipeline() {
      return OutlineGlassRenderer.value;
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }
}
