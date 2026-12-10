package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.RippleDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

public final class RippleRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final RippleDrawData rippleDrawData;
   private final ScreenRect screenRect2;

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      int count = RippleRenderer.getInstance().enqueue(this.rippleDrawData);
      if (count >= 0) {
         this.vertex(vertexConsumer, this.rippleDrawData.x(), this.rippleDrawData.y(), 0.0F, 0.0F, count);
         this.vertex(vertexConsumer, this.rippleDrawData.x(), this.rippleDrawData.y() + this.rippleDrawData.height(), 0.0F, 1.0F, count);
         this.vertex(vertexConsumer, this.rippleDrawData.x() + this.rippleDrawData.width(), this.rippleDrawData.y() + this.rippleDrawData.height(), 1.0F, 1.0F, count);
         this.vertex(vertexConsumer, this.rippleDrawData.x() + this.rippleDrawData.width(), this.rippleDrawData.y(), 1.0F, 0.0F, count);
      }
   }

   @Override
   public ScreenRect bounds() {
      return new ScreenRect(
            Math.round(this.rippleDrawData.x()), Math.round(this.rippleDrawData.y()), Math.round(this.rippleDrawData.width()), Math.round(this.rippleDrawData.height())
         )
         .transformEachVertex(this.matrix3x2f2);
   }

   public RippleRenderState(Matrix3x2f matrix3x2f, RippleDrawData initialRippleDrawData, ScreenRect screenRect) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.rippleDrawData = initialRippleDrawData;
      this.screenRect2 = screenRect;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, float value4, float value5, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).texture(value4, value5).lineWidth(count + 1);
   }

   @Override
   public RenderPipeline pipeline() {
      return RippleRenderer.value;
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }
}
