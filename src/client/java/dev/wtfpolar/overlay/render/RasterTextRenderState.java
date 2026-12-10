package dev.wtfpolar.overlay.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class RasterTextRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final TextureSetup textureSetup2;
   private final ScreenRect screenRect2;
   private final List<RasterTextRenderState.RasterTextRenderEntry> rasterTextRenderEntrys = new ArrayList<>(64);
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      for (RasterTextRenderState.RasterTextRenderEntry rasterTextRenderEntry : this.rasterTextRenderEntrys) {
         this.vertex(vertexConsumer, rasterTextRenderEntry.x0(), rasterTextRenderEntry.y0(), rasterTextRenderEntry.u0(), rasterTextRenderEntry.v0(), rasterTextRenderEntry.colorTopLeft());
         this.vertex(vertexConsumer, rasterTextRenderEntry.x0(), rasterTextRenderEntry.y1(), rasterTextRenderEntry.u0(), rasterTextRenderEntry.v1(), rasterTextRenderEntry.colorBottomLeft());
         this.vertex(vertexConsumer, rasterTextRenderEntry.x1(), rasterTextRenderEntry.y1(), rasterTextRenderEntry.u1(), rasterTextRenderEntry.v1(), rasterTextRenderEntry.colorBottomRight());
         this.vertex(vertexConsumer, rasterTextRenderEntry.x1(), rasterTextRenderEntry.y0(), rasterTextRenderEntry.u1(), rasterTextRenderEntry.v0(), rasterTextRenderEntry.colorTopRight());
      }
   }

   @Override
   public ScreenRect bounds() {
      if (this.rasterTextRenderEntrys.isEmpty()) {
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
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }

   @Override
   public RenderPipeline pipeline() {
      return TextAtlasRenderer.value;
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, float value4, float value5, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).texture(value4, value5).color(count);
   }

   RasterTextRenderState(Matrix3x2f matrix3x2f, TextureSetup textureSetup, ScreenRect screenRect) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.textureSetup2 = textureSetup;
      this.screenRect2 = screenRect;
   }

   void add(
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count,
      int count2,
      int count3,
      int count4
   ) {
      this.rasterTextRenderEntrys
         .add(
            new RasterTextRenderState.RasterTextRenderEntry(
               value2,
               value3,
               value4,
               value5,
               value6,
               value7,
               value8,
               value9,
               count,
               count2,
               count3,
               count4
            )
         );
      this.min2 = Math.min(this.min2, value2);
      this.min3 = Math.min(this.min3, value3);
      this.max2 = Math.max(this.max2, value4);
      this.max3 = Math.max(this.max3, value5);
   }

   @Override
   public TextureSetup textureSetup() {
      return this.textureSetup2;
   }

   private record RasterTextRenderEntry(
      float x0,
      float y0,
      float x1,
      float y1,
      float u0,
      float v0,
      float u1,
      float v1,
      int colorTopLeft,
      int colorTopRight,
      int colorBottomRight,
      int colorBottomLeft
   ) {
   }
}
