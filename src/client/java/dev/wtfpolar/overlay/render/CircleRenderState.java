package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.CircleDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class CircleRenderState implements SimpleGuiElementRenderState {
   private final CircleDrawData circleDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }

   private static float extent(CircleDrawData newCircleDrawData) {
      return newCircleDrawData.radius() + Math.max(newCircleDrawData.smoothness(), 0.0F);
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(count, count2, 255, 255).lineWidth(count3 + 1);
   }

   CircleRenderState(Matrix3x2f matrix3x2f, CircleDrawData initialCircleDrawData, ScreenRect screenRect) {
      this.circleDrawData = initialCircleDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      float value2 = extent(initialCircleDrawData);
      int count = (int)Math.floor(initialCircleDrawData.x() - value2);
      int count2 = (int)Math.floor(initialCircleDrawData.y() - value2);
      int count3 = (int)Math.ceil(value2 * 2.0F);
      ScreenRect screenRect2 = new ScreenRect(count, count2, count3, count3).transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = CircleRenderer.getInstance().enqueue(this.circleDrawData);
      if (count >= 0) {
         float value2 = extent(this.circleDrawData);
         float x2 = this.circleDrawData.x() - value2;
         float y2 = this.circleDrawData.y() - value2;
         float x3 = this.circleDrawData.x() + value2;
         float y3 = this.circleDrawData.y() + value2;
         this.vertex(vertexConsumer, x2, y2, 0, 0, count);
         this.vertex(vertexConsumer, x2, y3, 0, 255, count);
         this.vertex(vertexConsumer, x3, y3, 255, 255, count);
         this.vertex(vertexConsumer, x3, y2, 255, 0, count);
      }
   }

   @Override
   public RenderPipeline pipeline() {
      return CircleRenderer.value;
   }
}
