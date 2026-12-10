package dev.wtfpolar.overlay.render;

import dev.wtfpolar.mixin.overlay.DrawContextMixin;
import dev.wtfpolar.overlay.render.ShapeDrawing;
import dev.wtfpolar.overlay.render.ScissorStack;
import dev.wtfpolar.overlay.render.CornerRadii;
import dev.wtfpolar.overlay.render.ShapePipelines;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import net.minecraft.util.math.MathHelper;
import org.joml.Matrix3x2f;

public final class GlassShapeRenderer {
   private GlassShapeRenderer() {
   }

   public static void drawGlassShape(
      DrawContext drawContext,
      TextureSetup newTextureSetup,
      Matrix3x2f matrix3x2f,
      float value,
      float value2,
      float value3,
      float value4,
      CornerRadii cornerRadii,
      float value5,
      int count,
      float value6,
      float value7,
      int count2,
      float value8,
      boolean flag
   ) {
      if (drawContext != null && newTextureSetup != null && !(value3 <= 0.0F) && !(value4 <= 0.0F) && !(value5 <= 0.0F)) {
         float instance = MinecraftClient.getInstance().getWindow().getScaleFactor() * matrix3x2f.m00();
         ScreenRect screenRect = ScissorStack.getPeek();
         ScreenRect screenRect2 = ShapeDrawing.transformRect(matrix3x2f, screenRect, value, value2, value3, value4);
         if (screenRect2 != null) {
            int count3 = MathHelper.clamp(Math.round(MathHelper.clamp(value6, 0.0F, 1.0F) * 255.0F), 0, 255) << 24 | count & 16777215;
            ((DrawContextMixin)drawContext)
               .getGuiRenderState()
               .addSimpleElement(
                  new GlassShapeRenderer.GlassShapeEntry(
                     newTextureSetup,
                     new Matrix3x2f(matrix3x2f),
                     value,
                     value2,
                     value + value3,
                     value2 + value4,
                     count3,
                     ShapeDrawing.encodeRadius(cornerRadii.maxRadius() * instance, cornerRadii.isRelative()),
                     getClamp(value7),
                     getClamp(value8),
                     (count2 >> 16 & 0xFF) / 255.0F,
                     (count2 >> 8 & 0xFF) / 255.0F,
                     (count2 & 0xFF) / 255.0F,
                     value5 * instance,
                     flag,
                     screenRect,
                     screenRect2
                  )
               );
         }
      }
   }

   private static short getClamp(float value) {
      return (short)MathHelper.clamp(Math.round(MathHelper.clamp(value, 0.0F, 1.0F) * 8192.0F), 0, 32767);
   }

   record GlassShapeEntry(
      TextureSetup textureSetup,
      Matrix3x2f pose,
      float x1,
      float y1,
      float x2,
      float y2,
      int color,
      short radius,
      short tintAmount,
      short shadowStrength,
      float shadowR,
      float shadowG,
      float shadowB,
      float spread,
      boolean include2D,
      ScreenRect scissorArea,
      ScreenRect bounds
   ) implements SimpleGuiElementRenderState {
      private void emit(VertexConsumer vertexConsumer, float value, float value2, float value3, float value4) {
         vertexConsumer.vertex(this.pose, value, value2)
            .color(this.color)
            .texture(value3, value4)
            .overlay(this.radius, this.tintAmount)
            .light(this.shadowStrength, 0)
            .normal(this.shadowR, this.shadowG, this.shadowB)
            .lineWidth(this.spread);
      }

      @Override
      public void setupVertices(VertexConsumer vertexConsumer) {
         this.emit(vertexConsumer, this.x1, this.y1, 0.0F, 0.0F);
         this.emit(vertexConsumer, this.x1, this.y2, 0.0F, 1.0F);
         this.emit(vertexConsumer, this.x2, this.y2, 1.0F, 1.0F);
         this.emit(vertexConsumer, this.x2, this.y1, 1.0F, 0.0F);
      }

      @Override
      public RenderPipeline pipeline() {
         return this.include2D ? ShapePipelines.GLASS_BLUR : ShapePipelines.GLASS;
      }
   }
}
