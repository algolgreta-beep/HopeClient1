package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.SoftGlowDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class SoftGlowRenderState implements SimpleGuiElementRenderState {
   private final SoftGlowDrawData softGlowDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }

   SoftGlowRenderState(Matrix3x2f matrix3x2f, SoftGlowDrawData initialSoftGlowDrawData, ScreenRect screenRect) {
      this.softGlowDrawData = initialSoftGlowDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      float centerX2 = initialSoftGlowDrawData.centerX();
      float centerY2 = initialSoftGlowDrawData.centerY();
      float extentX2 = initialSoftGlowDrawData.extentX();
      float extentY2 = initialSoftGlowDrawData.extentY();
      int count = (int)Math.floor(centerX2 - extentX2);
      int count2 = (int)Math.floor(centerY2 - extentY2);
      int count3 = (int)Math.ceil(extentX2 * 2.0F);
      int count4 = (int)Math.ceil(extentY2 * 2.0F);
      ScreenRect screenRect2 = new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count, int count2, int count3) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(count, count2, 255, 255).lineWidth(count3 + 1);
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = SoftGlowRenderer.getInstance().enqueue(this.softGlowDrawData);
      if (count >= 0) {
         float centerX2 = this.softGlowDrawData.centerX();
         float centerY2 = this.softGlowDrawData.centerY();
         float extentX2 = this.softGlowDrawData.extentX();
         float extentY2 = this.softGlowDrawData.extentY();
         float value2 = centerX2 - extentX2;
         float value3 = centerY2 - extentY2;
         float value4 = centerX2 + extentX2;
         float value5 = centerY2 + extentY2;
         this.vertex(vertexConsumer, value2, value3, 0, 0, count);
         this.vertex(vertexConsumer, value2, value5, 0, 255, count);
         this.vertex(vertexConsumer, value4, value5, 255, 255, count);
         this.vertex(vertexConsumer, value4, value3, 255, 0, count);
      }
   }

   @Override
   public RenderPipeline pipeline() {
      return SoftGlowRenderer.value;
   }
}
