package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.RectDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class RectRenderState implements SimpleGuiElementRenderState {
   private final RectDrawData rectDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;

   @Override
   public RenderPipeline pipeline() {
      return RectDefaultRenderer.value;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = RectDefaultRenderer.getInstance().enqueue(this.rectDrawData);
      if (count >= 0) {
         float x2 = this.rectDrawData.x();
         float y2 = this.rectDrawData.y();
         float x3 = this.rectDrawData.x() + this.rectDrawData.width();
         float y3 = this.rectDrawData.y() + this.rectDrawData.height();
         this.vertex(vertexConsumer, x2, y2, 0, 0, count);
         this.vertex(vertexConsumer, x2, y3, 0, 255, count);
         this.vertex(vertexConsumer, x3, y3, 255, 255, count);
         this.vertex(vertexConsumer, x3, y2, 255, 0, count);
      }
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   RectRenderState(Matrix3x2f matrix3x2f, RectDrawData initialRectDrawData, ScreenRect screenRect) {
      this.rectDrawData = initialRectDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      ScreenRect screenRect2 = new ScreenRect(
            (int)Math.floor(initialRectDrawData.x()),
            (int)Math.floor(initialRectDrawData.y()),
            (int)Math.ceil(initialRectDrawData.width()) + 1,
            (int)Math.ceil(initialRectDrawData.height()) + 1
         )
         .transformEachVertex(this.matrix3x2f2);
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
