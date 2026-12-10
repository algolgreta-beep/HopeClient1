package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.BlurDrawBatch;
import dev.wtfpolar.overlay.render.ShapeDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class ShapeRenderState implements SimpleGuiElementRenderState {
   private final ShapeDrawData shapeDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;
   private final BlurDrawBatch blurDrawBatch;

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(this.shapeDrawData.color()).lineWidth(count + 1);
   }

   ShapeRenderState(Matrix3x2f matrix3x2f, ShapeDrawData initialShapeDrawData, ScreenRect screenRect, BlurDrawBatch initialBlurDrawBatch) {
      this.shapeDrawData = initialShapeDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      this.blurDrawBatch = initialBlurDrawBatch;
      ScreenRect screenRect2 = new ScreenRect(
            Math.round(initialShapeDrawData.x()), Math.round(initialShapeDrawData.y()), Math.round(initialShapeDrawData.width()), Math.round(initialShapeDrawData.height())
         )
         .transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public TextureSetup textureSetup() {
      return this.blurDrawBatch.textureSetup4;
   }

   @Override
   public RenderPipeline pipeline() {
      return ShapeRenderer.value;
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = ShapeRenderer.getInstance().enqueue(this.shapeDrawData, this.blurDrawBatch);
      if (count >= 0) {
         float x2 = this.shapeDrawData.x();
         float y2 = this.shapeDrawData.y();
         float x3 = this.shapeDrawData.x() + this.shapeDrawData.width();
         float y3 = this.shapeDrawData.y() + this.shapeDrawData.height();
         this.vertex(vertexConsumer, x2, y2, count);
         this.vertex(vertexConsumer, x2, y3, count);
         this.vertex(vertexConsumer, x3, y3, count);
         this.vertex(vertexConsumer, x3, y2, count);
      }
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }
}
