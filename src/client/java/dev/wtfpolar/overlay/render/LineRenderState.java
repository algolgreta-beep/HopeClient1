package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.LineDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class LineRenderState implements SimpleGuiElementRenderState {
   private final LineDrawData lineDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;

   LineRenderState(Matrix3x2f matrix3x2f, LineDrawData initialLineDrawData, ScreenRect screenRect) {
      this.lineDrawData = initialLineDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      float value2 = Math.min(initialLineDrawData.x1(), initialLineDrawData.x2()) - initialLineDrawData.thickness();
      float value3 = Math.min(initialLineDrawData.y1(), initialLineDrawData.y2()) - initialLineDrawData.thickness();
      float value4 = Math.max(initialLineDrawData.x1(), initialLineDrawData.x2()) + initialLineDrawData.thickness();
      float value5 = Math.max(initialLineDrawData.y1(), initialLineDrawData.y2()) + initialLineDrawData.thickness();
      ScreenRect screenRect2 = new ScreenRect(
            Math.round(value2), Math.round(value3), Math.round(value4 - value2), Math.round(value5 - value3)
         )
         .transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = LineRenderer.getInstance().enqueue(this.lineDrawData);
      if (count >= 0) {
         float[] floatArray = this.lineDrawData.corners();
         this.vertex(vertexConsumer, floatArray[0], floatArray[1], 0, 0, count);
         this.vertex(vertexConsumer, floatArray[2], floatArray[3], 0, 255, count);
         this.vertex(vertexConsumer, floatArray[4], floatArray[5], 255, 255, count);
         this.vertex(vertexConsumer, floatArray[6], floatArray[7], 255, 0, count);
      }
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(count, count2, 255, 255).lineWidth(count3 + 1);
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   @Override
   public RenderPipeline pipeline() {
      return LineRenderer.value;
   }
}
