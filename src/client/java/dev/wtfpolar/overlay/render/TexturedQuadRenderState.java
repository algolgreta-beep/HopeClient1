package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.CachedTexture;
import dev.wtfpolar.overlay.render.TexturedQuadDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class TexturedQuadRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final CachedTexture cachedTexture;
   private final ScreenRect screenRect2;
   private final boolean flag;
   private final boolean flag2;
   private final List<TexturedQuadDrawData> texturedQuadDrawDatas = new ArrayList<>(16);
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   @Override
   public ScreenRect bounds() {
      if (this.texturedQuadDrawDatas.isEmpty()) {
         return new ScreenRect(0, 0, 1, 1);
      }

      int count = (int)Math.floor(this.min2);
      int count2 = (int)Math.floor(this.min3);
      int count3 = Math.max(1, (int)Math.ceil(this.max2 - this.min2));
      int count4 = Math.max(1, (int)Math.ceil(this.max3 - this.min3));
      ScreenRect screenRect = new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
      return this.screenRect2 == null ? screenRect : this.screenRect2.intersection(screenRect);
   }

   @Override
   public TextureSetup textureSetup() {
      return this.cachedTexture.setup(this.flag);
   }

   private void includeBounds(TexturedQuadDrawData texturedQuadDrawData) {
      float x2 = texturedQuadDrawData.x();
      float y2 = texturedQuadDrawData.y();
      float x3 = texturedQuadDrawData.x() + texturedQuadDrawData.width();
      float y3 = texturedQuadDrawData.y() + texturedQuadDrawData.height();
      this.include(rotatedX(texturedQuadDrawData, x2, y2), rotatedY(texturedQuadDrawData, x2, y2));
      this.include(rotatedX(texturedQuadDrawData, x2, y3), rotatedY(texturedQuadDrawData, x2, y3));
      this.include(rotatedX(texturedQuadDrawData, x3, y3), rotatedY(texturedQuadDrawData, x3, y3));
      this.include(rotatedX(texturedQuadDrawData, x3, y2), rotatedY(texturedQuadDrawData, x3, y2));
   }

   private void include(float value, float value4) {
      this.min2 = Math.min(this.min2, value);
      this.min3 = Math.min(this.min3, value4);
      this.max2 = Math.max(this.max2, value);
      this.max3 = Math.max(this.max3, value4);
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      for (TexturedQuadDrawData texturedQuadDrawData : this.texturedQuadDrawDatas) {
         int count = ImageRenderer.getInstance2().enqueue(texturedQuadDrawData);
         if (count >= 0) {
            float x2 = texturedQuadDrawData.x();
            float y2 = texturedQuadDrawData.y();
            float x3 = texturedQuadDrawData.x() + texturedQuadDrawData.width();
            float y3 = texturedQuadDrawData.y() + texturedQuadDrawData.height();
            this.vertex(vertexConsumer, texturedQuadDrawData, x2, y2, texturedQuadDrawData.u0(), texturedQuadDrawData.v0(), 0, 0, count);
            this.vertex(vertexConsumer, texturedQuadDrawData, x2, y3, texturedQuadDrawData.u0(), texturedQuadDrawData.v1(), 0, 255, count);
            this.vertex(vertexConsumer, texturedQuadDrawData, x3, y3, texturedQuadDrawData.u1(), texturedQuadDrawData.v1(), 255, 255, count);
            this.vertex(vertexConsumer, texturedQuadDrawData, x3, y2, texturedQuadDrawData.u1(), texturedQuadDrawData.v0(), 255, 0, count);
         }
      }
   }

   TexturedQuadRenderState(Matrix3x2f matrix3x2f, CachedTexture initialCachedTexture, ScreenRect screenRect, boolean flag3, boolean flag4) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.cachedTexture = initialCachedTexture;
      this.screenRect2 = screenRect;
      this.flag = flag3;
      this.flag2 = flag4;
   }

   private static float rotatedY(TexturedQuadDrawData texturedQuadDrawData, float value, float value4) {
      float rotationDegrees2 = texturedQuadDrawData.rotationDegrees();
      if (rotationDegrees2 != 0.0F && Float.isFinite(rotationDegrees2)) {
         double toRadians2 = Math.toRadians(rotationDegrees2);
         float rotationOriginX2 = value - texturedQuadDrawData.rotationOriginX();
         float rotationOriginY2 = value4 - texturedQuadDrawData.rotationOriginY();
         return texturedQuadDrawData.rotationOriginY() + (float)(rotationOriginX2 * Math.sin(toRadians2) + rotationOriginY2 * Math.cos(toRadians2));
      } else {
         return value4;
      }
   }

   void add(TexturedQuadDrawData texturedQuadDrawData) {
      this.texturedQuadDrawDatas.add(texturedQuadDrawData);
      this.includeBounds(texturedQuadDrawData);
   }

   @Override
   public RenderPipeline pipeline() {
      return this.flag2 ? ImageRenderer.value3 : ImageRenderer.value2;
   }

   private static float rotatedX(TexturedQuadDrawData texturedQuadDrawData, float value, float value4) {
      float rotationDegrees2 = texturedQuadDrawData.rotationDegrees();
      if (rotationDegrees2 != 0.0F && Float.isFinite(rotationDegrees2)) {
         double toRadians2 = Math.toRadians(rotationDegrees2);
         float rotationOriginX2 = value - texturedQuadDrawData.rotationOriginX();
         float rotationOriginY2 = value4 - texturedQuadDrawData.rotationOriginY();
         return texturedQuadDrawData.rotationOriginX() + (float)(rotationOriginX2 * Math.cos(toRadians2) - rotationOriginY2 * Math.sin(toRadians2));
      } else {
         return value;
      }
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }

   private void vertex(
      VertexConsumer vertexConsumer,
      TexturedQuadDrawData texturedQuadDrawData,
      float value,
      float value4,
      float value5,
      float value6,
      int count,
      int count2,
      int count3
   ) {
      float value7 = rotatedX(texturedQuadDrawData, value, value4);
      float value8 = rotatedY(texturedQuadDrawData, value, value4);
      vertexConsumer.vertex(this.matrix3x2f2, value7, value8)
         .texture(value5, value6)
         .color(count, count2, 255, 255)
         .lineWidth(count3 + 1);
   }
}
