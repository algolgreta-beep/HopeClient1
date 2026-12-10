package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.GlowDrawBatch;
import dev.wtfpolar.overlay.render.GlowCompositeDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class GlowCompositeRenderState implements SimpleGuiElementRenderState {
   private final GlowCompositeDrawData glowCompositeDrawData;
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect3;
   private final ScreenRect screenRect4;
   private final GlowDrawBatch glowDrawBatch;

   @Override
   public RenderPipeline pipeline() {
      return GlowCompositeRenderer.value;
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect3;
   }

   @Override
   public TextureSetup textureSetup() {
      return this.glowDrawBatch.textureSetup2;
   }

   GlowCompositeRenderState(Matrix3x2f matrix3x2f, GlowCompositeDrawData initialGlowCompositeDrawData, ScreenRect screenRect, GlowDrawBatch initialGlowDrawBatch) {
      this.glowCompositeDrawData = initialGlowCompositeDrawData;
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect3 = screenRect;
      this.glowDrawBatch = initialGlowDrawBatch;
      float effectivePad2 = initialGlowCompositeDrawData.effectivePad();
      ScreenRect screenRect2 = new ScreenRect(
            Math.round(initialGlowCompositeDrawData.x() - effectivePad2),
            Math.round(initialGlowCompositeDrawData.y() - effectivePad2),
            Math.round(initialGlowCompositeDrawData.width() + effectivePad2 * 2.0F),
            Math.round(initialGlowCompositeDrawData.height() + effectivePad2 * 2.0F)
         )
         .transformEachVertex(this.matrix3x2f2);
      this.screenRect4 = screenRect == null ? screenRect2 : screenRect.intersection(screenRect2);
   }

   @Override
   public ScreenRect bounds() {
      return this.screenRect4;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).color(this.glowCompositeDrawData.color()).lineWidth(count + 1);
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = GlowCompositeRenderer.getInstance2().enqueue(this.glowCompositeDrawData, this.glowDrawBatch);
      if (count >= 0) {
         float effectivePad2 = this.glowCompositeDrawData.effectivePad();
         float x2 = this.glowCompositeDrawData.x() - effectivePad2;
         float y2 = this.glowCompositeDrawData.y() - effectivePad2;
         float x3 = this.glowCompositeDrawData.x() + this.glowCompositeDrawData.width() + effectivePad2;
         float y3 = this.glowCompositeDrawData.y() + this.glowCompositeDrawData.height() + effectivePad2;
         this.vertex(vertexConsumer, x2, y2, count);
         this.vertex(vertexConsumer, x2, y3, count);
         this.vertex(vertexConsumer, x3, y3, count);
         this.vertex(vertexConsumer, x3, y2, count);
      }
   }
}
