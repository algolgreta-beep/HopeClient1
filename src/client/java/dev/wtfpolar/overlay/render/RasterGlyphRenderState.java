package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.RasterGlyphQuad;
import dev.wtfpolar.overlay.render.PixelSnap;
import dev.wtfpolar.overlay.render.FontVertexQuad;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class RasterGlyphRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final FontTexture fontTexture;
   private final ScreenRect screenRect2;
   private final RenderPipeline renderPipeline2;
   private final List<FontVertexQuad> fontVertexQuads = new ArrayList<>(128);
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   @Override
   public ScreenRect bounds() {
      if (this.fontVertexQuads.isEmpty()) {
         return new ScreenRect(0, 0, 1, 1);
      }

      int count = (int)Math.floor(this.min2);
      int count2 = (int)Math.floor(this.min3);
      int count3 = Math.max(1, (int)Math.ceil(this.max2 - this.min2));
      int count4 = Math.max(1, (int)Math.ceil(this.max3 - this.min3));
      ScreenRect screenRect = new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
      return this.screenRect2 == null ? screenRect : this.screenRect2.intersection(screenRect);
   }

   private void vertex(VertexConsumer vertexConsumer, float value, float value2, float value3, float value4, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value, value2).texture(value3, value4).color(count);
   }

   private void include(float value, float value2) {
      this.min2 = Math.min(this.min2, value);
      this.min3 = Math.min(this.min3, value2);
      this.max2 = Math.max(this.max2, value);
      this.max3 = Math.max(this.max3, value2);
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      for (FontVertexQuad fontVertexQuad : this.fontVertexQuads) {
         this.vertex(vertexConsumer, fontVertexQuad.x0(), fontVertexQuad.y0(), fontVertexQuad.u0(), fontVertexQuad.v0(), fontVertexQuad.colorTopLeft());
         this.vertex(vertexConsumer, fontVertexQuad.x1(), fontVertexQuad.y1(), fontVertexQuad.u0(), fontVertexQuad.v1(), fontVertexQuad.colorBottomLeft());
         this.vertex(
            vertexConsumer, fontVertexQuad.x2(), fontVertexQuad.y2(), fontVertexQuad.u1(), fontVertexQuad.v1(), fontVertexQuad.colorBottomRight()
         );
         this.vertex(
            vertexConsumer, fontVertexQuad.x3(), fontVertexQuad.y3(), fontVertexQuad.u1(), fontVertexQuad.v0(), fontVertexQuad.colorTopRight()
         );
      }
   }

   void add(
      List<RasterGlyphQuad> list,
      float value,
      float value2,
      int count,
      int count2,
      int count3,
      int count4,
      float value3,
      float value4,
      float value5,
      boolean flag,
      boolean flag2,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
      boolean flag3
   ) {
      boolean flag4 = Math.abs(value3) < 0.001F;
      if (flag4 && flag3) {
         value = PixelSnap.snap(value);
         value2 = PixelSnap.snap(value2);
      }

      float toRadians2 = (float)Math.toRadians(value3);
      float value11 = (float)Math.sin(toRadians2);
      float value12 = (float)Math.cos(toRadians2);

      for (RasterGlyphQuad rasterGlyphQuad : list) {
         float x02 = rasterGlyphQuad.x0() + value;
         float y02 = rasterGlyphQuad.y0() + value2;
         float x12 = rasterGlyphQuad.x1() + value;
         float y12 = rasterGlyphQuad.y1() + value2;
         float[] floatArray = this.rotate(x02, y02, value4, value5, value11, value12);
         float[] floatArray2 = this.rotate(x02, y12, value4, value5, value11, value12);
         float[] floatArray3 = this.rotate(x12, y12, value4, value5, value11, value12);
         float[] floatArray4 = this.rotate(x12, y02, value4, value5, value11, value12);
         this.fontVertexQuads
            .add(
               new FontVertexQuad(
                  floatArray[0],
                  floatArray[1],
                  floatArray2[0],
                  floatArray2[1],
                  floatArray3[0],
                  floatArray3[1],
                  floatArray4[0],
                  floatArray4[1],
                  rasterGlyphQuad.u0(),
                  rasterGlyphQuad.v0(),
                  rasterGlyphQuad.u1(),
                  rasterGlyphQuad.v1(),
                  this.fadeColor(count, floatArray[0], flag, flag2, value6, value7, value8, value9, value10),
                  this.fadeColor(count2, floatArray4[0], flag, flag2, value6, value7, value8, value9, value10),
                  this.fadeColor(count3, floatArray3[0], flag, flag2, value6, value7, value8, value9, value10),
                  this.fadeColor(count4, floatArray2[0], flag, flag2, value6, value7, value8, value9, value10)
               )
            );
         this.include(floatArray[0], floatArray[1]);
         this.include(floatArray2[0], floatArray2[1]);
         this.include(floatArray3[0], floatArray3[1]);
         this.include(floatArray4[0], floatArray4[1]);
      }
   }

   private float smoothstep(float value) {
      return value * value * (3.0F - 2.0F * value);
   }

   @Override
   public RenderPipeline pipeline() {
      return this.renderPipeline2;
   }

   RasterGlyphRenderState(Matrix3x2f matrix3x2f, FontTexture initialFontTexture, ScreenRect screenRect, RenderPipeline renderPipeline) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.fontTexture = initialFontTexture;
      this.screenRect2 = screenRect;
      this.renderPipeline2 = renderPipeline;
   }

   private float clamp(float value, float value2, float value3) {
      return Math.max(value2, Math.min(value3, value));
   }

   private int fadeColor(
      int count,
      float value,
      boolean flag,
      boolean flag2,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6
   ) {
      if ((flag || flag2) && !(value4 <= 0.0F) && !(value3 <= value2) && (!(value5 <= 0.001F) || !(value6 <= 0.001F))) {
         float value7 = 1.0F;
         if (flag) {
            float smoothstep2 = this.smoothstep(this.clamp((value - value2) / value4, 0.0F, 1.0F));
            value7 = Math.min(value7, 1.0F - this.clamp(value5, 0.0F, 1.0F) * (1.0F - smoothstep2));
         }

         if (flag2) {
            float smoothstep2 = this.smoothstep(this.clamp((value3 - value) / value4, 0.0F, 1.0F));
            value7 = Math.min(value7, 1.0F - this.clamp(value6, 0.0F, 1.0F) * (1.0F - smoothstep2));
         }

         int smoothstep2 = count >>> 24 & 0xFF;
         return Math.round(smoothstep2 * value7) << 24 | count & 16777215;
      } else {
         return count;
      }
   }

   @Override
   public TextureSetup textureSetup() {
      return this.fontTexture.getTextureSetup();
   }

   private float[] rotate(float value, float value2, float value3, float value4, float value5, float value6) {
      float value7 = value - value3;
      float value8 = value2 - value4;
      return new float[]{
         value3 + value7 * value6 - value8 * value5, value4 + value7 * value5 + value8 * value6
      };
   }
}
