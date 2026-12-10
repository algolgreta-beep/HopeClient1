package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.ShimmerDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class ShimmerRenderState implements SimpleGuiElementRenderState {
   private final ShimmerDrawData shimmerDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;

   ShimmerRenderState(Matrix3x2f matrix3x2f, ShimmerDrawData initialShimmerDrawData, ScreenRect screenRect) {
      this.shimmerDrawData = initialShimmerDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      float spanX2 = initialShimmerDrawData.spanX();
      float spanY2 = initialShimmerDrawData.spanY();
      float centerX2 = initialShimmerDrawData.centerX();
      float centerY2 = initialShimmerDrawData.centerY() - initialShimmerDrawData.lift() * 0.5F;
      int count = (int)Math.floor(centerX2 - spanX2);
      int count2 = (int)Math.floor(centerY2 - spanY2);
      int count3 = (int)Math.ceil(spanX2 * 2.0F);
      int count4 = (int)Math.ceil(spanY2 * 2.0F);
      ScreenRect screenRect2 = new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = ArcDividerRenderer.getInstance().enqueue(this.shimmerDrawData);
      if (count >= 0) {
         float spanX2 = this.shimmerDrawData.spanX();
         float spanY2 = this.shimmerDrawData.spanY();
         float centerX2 = this.shimmerDrawData.centerX();
         float centerY2 = this.shimmerDrawData.centerY() - this.shimmerDrawData.lift() * 0.5F;
         float value2 = centerX2 - spanX2;
         float value3 = centerY2 - spanY2;
         float value4 = centerX2 + spanX2;
         float value5 = centerY2 + spanY2;
         this.vertex(vertexConsumer, value2, value3, 0, 0, count);
         this.vertex(vertexConsumer, value2, value5, 0, 255, count);
         this.vertex(vertexConsumer, value4, value5, 255, 255, count);
         this.vertex(vertexConsumer, value4, value3, 255, 0, count);
      }
   }

   @Override
   public RenderPipeline pipeline() {
      return ArcDividerRenderer.value;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(count, count2, 255, 255).lineWidth(count3 + 1);
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }
}
