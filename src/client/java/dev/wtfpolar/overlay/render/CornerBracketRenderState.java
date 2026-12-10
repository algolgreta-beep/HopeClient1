package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.CornerBracketDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class CornerBracketRenderState implements SimpleGuiElementRenderState {
   private final CornerBracketDrawData cornerBracketDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;

   CornerBracketRenderState(Matrix3x2f matrix3x2f, CornerBracketDrawData initialCornerBracketDrawData, ScreenRect screenRect) {
      this.cornerBracketDrawData = initialCornerBracketDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      float value2 = pad(initialCornerBracketDrawData);
      int count = (int)Math.floor(initialCornerBracketDrawData.x() - value2);
      int count2 = (int)Math.floor(initialCornerBracketDrawData.y() - value2);
      int count3 = (int)Math.ceil(initialCornerBracketDrawData.x() + initialCornerBracketDrawData.size() + value2) - count;
      int count4 = (int)Math.ceil(initialCornerBracketDrawData.y() + initialCornerBracketDrawData.size() + value2) - count2;
      ScreenRect screenRect2 = new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = CornerBracketRenderer.getInstance().enqueue(this.cornerBracketDrawData);
      if (count >= 0) {
         float value2 = pad(this.cornerBracketDrawData);
         float x2 = this.cornerBracketDrawData.x() - value2;
         float y2 = this.cornerBracketDrawData.y() - value2;
         float x3 = this.cornerBracketDrawData.x() + this.cornerBracketDrawData.size() + value2;
         float y3 = this.cornerBracketDrawData.y() + this.cornerBracketDrawData.size() + value2;
         int quadrant2 = this.cornerBracketDrawData.quadrant() & 3;
         boolean flag = quadrant2 == 0 || quadrant2 == 3;
         boolean flag2 = quadrant2 == 0 || quadrant2 == 1;
         int count2 = flag ? 255 : 0;
         int count3 = 255 - count2;
         int count4 = flag2 ? 255 : 0;
         int count5 = 255 - count4;
         this.vertex(vertexConsumer, x2, y2, count2, count4, count);
         this.vertex(vertexConsumer, x2, y3, count2, count5, count);
         this.vertex(vertexConsumer, x3, y3, count3, count5, count);
         this.vertex(vertexConsumer, x3, y2, count3, count4, count);
      }
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(count, count2, 255, 255).lineWidth(count3 + 1);
   }

   private static float pad(CornerBracketDrawData newCornerBracketDrawData) {
      return Math.max(newCornerBracketDrawData.smoothness(), 0.05F);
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
   public RenderPipeline pipeline() {
      return CornerBracketRenderer.value;
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }
}
