package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.BlobDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class BlobRenderState implements SimpleGuiElementRenderState {
   private final BlobDrawData blobDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;

   @Override
   public RenderPipeline pipeline() {
      return BlobRenderer.value;
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = BlobRenderer.getInstance().enqueue(this.blobDrawData);
      if (count >= 0) {
         float x2 = this.blobDrawData.x();
         float y2 = this.blobDrawData.y();
         float x3 = this.blobDrawData.x() + this.blobDrawData.w();
         float y3 = this.blobDrawData.y() + this.blobDrawData.h();
         this.vertex(vertexConsumer, x2, y2, 0, 0, count);
         this.vertex(vertexConsumer, x2, y3, 0, 255, count);
         this.vertex(vertexConsumer, x3, y3, 255, 255, count);
         this.vertex(vertexConsumer, x3, y2, 255, 0, count);
      }
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   BlobRenderState(Matrix3x2f matrix3x2f, BlobDrawData initialBlobDrawData, ScreenRect screenRect) {
      this.blobDrawData = initialBlobDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      int count = (int)Math.floor(initialBlobDrawData.x());
      int count2 = (int)Math.floor(initialBlobDrawData.y());
      int count3 = (int)Math.ceil(initialBlobDrawData.x() + initialBlobDrawData.w()) - count;
      int count4 = (int)Math.ceil(initialBlobDrawData.y() + initialBlobDrawData.h()) - count2;
      ScreenRect screenRect2 = new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(count, count2, 255, 255).lineWidth(count3 + 1);
   }
}
