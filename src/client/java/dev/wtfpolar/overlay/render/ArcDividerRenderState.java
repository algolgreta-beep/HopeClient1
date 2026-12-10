package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.ArcDividerDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class ArcDividerRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final ArcDividerDrawData arcDividerDrawData;
   private final ScreenRect screenRect2;

   ArcDividerDrawData shimmer() {
      return this.arcDividerDrawData;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, float value4, float value5, int count, int count2) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).texture(value4, value5).color(count).lineWidth(count2 + 1);
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = ShimmerRenderer.getInstance().enqueue(this);
      if (count >= 0) {
         float x2 = this.arcDividerDrawData.x();
         float y2 = this.arcDividerDrawData.y();
         float x3 = this.arcDividerDrawData.x() + this.arcDividerDrawData.width();
         float y3 = this.arcDividerDrawData.y() + this.arcDividerDrawData.height();
         int color2 = this.arcDividerDrawData.color();
         this.vertex(vertexConsumer, x2, y2, 0.0F, 0.0F, color2, count);
         this.vertex(vertexConsumer, x2, y3, 0.0F, 1.0F, color2, count);
         this.vertex(vertexConsumer, x3, y3, 1.0F, 1.0F, color2, count);
         this.vertex(vertexConsumer, x3, y2, 1.0F, 0.0F, color2, count);
      }
   }

   @Override
   public RenderPipeline pipeline() {
      return ShimmerRenderer.value;
   }

   ArcDividerRenderState(Matrix3x2f matrix3x2f, ArcDividerDrawData initialArcDividerDrawData, ScreenRect screenRect) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.arcDividerDrawData = initialArcDividerDrawData;
      this.screenRect2 = screenRect;
   }

   @Override
   public ScreenRect bounds() {
      int count = (int)Math.floor(this.arcDividerDrawData.x());
      int count2 = (int)Math.floor(this.arcDividerDrawData.y());
      int count3 = Math.max(1, (int)Math.ceil(this.arcDividerDrawData.width()));
      int count4 = Math.max(1, (int)Math.ceil(this.arcDividerDrawData.height()));
      ScreenRect screenRect = new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
      return this.screenRect2 == null ? screenRect : this.screenRect2.intersection(screenRect);
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }
}
