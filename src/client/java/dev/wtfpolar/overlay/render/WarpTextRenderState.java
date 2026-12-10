package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.WarpTextDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class WarpTextRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final TextureSetup textureSetup2;
   private final ScreenRect screenRect2;
   private final WarpTextDrawData warpTextDrawData;

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, float value4, float value5, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).texture(value4, value5).color(this.warpTextDrawData.color()).lineWidth(count + 1);
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect2 != null
         ? this.screenRect2
         : new ScreenRect(
               (int)Math.floor(this.warpTextDrawData.x()),
               (int)Math.floor(this.warpTextDrawData.y()),
               Math.max(1, (int)Math.ceil(this.warpTextDrawData.width())),
               Math.max(1, (int)Math.ceil(this.warpTextDrawData.height()))
            )
            .transformEachVertex(this.matrix3x2f2);
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = WarpTextRenderer.getInstance2().enqueue(this.warpTextDrawData);
      if (count >= 0) {
         this.vertex(vertexConsumer, this.warpTextDrawData.x(), this.warpTextDrawData.y(), 0.0F, 0.0F, count);
         this.vertex(vertexConsumer, this.warpTextDrawData.x(), this.warpTextDrawData.y() + this.warpTextDrawData.height(), 0.0F, 1.0F, count);
         this.vertex(vertexConsumer, this.warpTextDrawData.x() + this.warpTextDrawData.width(), this.warpTextDrawData.y() + this.warpTextDrawData.height(), 1.0F, 1.0F, count);
         this.vertex(vertexConsumer, this.warpTextDrawData.x() + this.warpTextDrawData.width(), this.warpTextDrawData.y(), 1.0F, 0.0F, count);
      }
   }

   @Override
   public RenderPipeline pipeline() {
      return WarpTextRenderer.value;
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }

   WarpTextRenderState(Matrix3x2f matrix3x2f, TextureSetup textureSetup, ScreenRect screenRect, WarpTextDrawData initialWarpTextDrawData) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.textureSetup2 = textureSetup;
      this.screenRect2 = screenRect;
      this.warpTextDrawData = initialWarpTextDrawData;
   }

   @Override
   public TextureSetup textureSetup() {
      return this.textureSetup2;
   }
}
