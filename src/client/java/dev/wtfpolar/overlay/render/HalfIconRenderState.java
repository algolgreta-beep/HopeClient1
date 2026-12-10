package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.HalfIconDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class HalfIconRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final TextureSetup textureSetup2;
   private final List<HalfIconRenderState.HalfIconRenderEntry2> halfIconRenderEntry2s = new ArrayList<>(8);
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   @Override
   public TextureSetup textureSetup() {
      return this.textureSetup2;
   }

   boolean empty() {
      return this.halfIconRenderEntry2s.isEmpty();
   }

   @Override
   public ScreenRect scissorArea() {
      return null;
   }

   @Override
   public RenderPipeline pipeline() {
      return RectHalfIconRenderer.value;
   }

   void add(HalfIconDrawData halfIconDrawData, List<HalfIconRenderState.HalfIconRenderEntry> nested0453) {
      if (!nested0453.isEmpty()) {
         this.halfIconRenderEntry2s.add(new HalfIconRenderState.HalfIconRenderEntry2(halfIconDrawData, nested0453));
         this.min2 = Math.min(this.min2, halfIconDrawData.x());
         this.min3 = Math.min(this.min3, halfIconDrawData.y());
         this.max2 = Math.max(this.max2, halfIconDrawData.x() + halfIconDrawData.width());
         this.max3 = Math.max(this.max3, halfIconDrawData.y() + halfIconDrawData.height());
      }
   }

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      for (HalfIconRenderState.HalfIconRenderEntry2 halfIconRenderEntry2 : this.halfIconRenderEntry2s) {
         int count = RectHalfIconRenderer.getInstance().enqueue(halfIconRenderEntry2.rectangle());
         if (count >= 0) {
            for (HalfIconRenderState.HalfIconRenderEntry halfIconRenderEntry : halfIconRenderEntry2.quads()) {
               this.vertex(
                  vertexConsumer, halfIconRenderEntry.x0(), halfIconRenderEntry.y0(), halfIconRenderEntry.u0(), halfIconRenderEntry.v0(), halfIconRenderEntry.color(), count
               );
               this.vertex(
                  vertexConsumer, halfIconRenderEntry.x1(), halfIconRenderEntry.y1(), halfIconRenderEntry.u1(), halfIconRenderEntry.v1(), halfIconRenderEntry.color(), count
               );
               this.vertex(
                  vertexConsumer,
                  halfIconRenderEntry.x2(),
                  halfIconRenderEntry.y2(),
                  halfIconRenderEntry.u2(),
                  halfIconRenderEntry.v2(),
                  halfIconRenderEntry.color(),
                  count
               );
               this.vertex(
                  vertexConsumer,
                  halfIconRenderEntry.x3(),
                  halfIconRenderEntry.y3(),
                  halfIconRenderEntry.u3(),
                  halfIconRenderEntry.v3(),
                  halfIconRenderEntry.color(),
                  count
               );
            }
         }
      }
   }

   @Override
   public ScreenRect bounds() {
      return this.halfIconRenderEntry2s.isEmpty()
         ? new ScreenRect(0, 0, 1, 1)
         : new ScreenRect(
               (int)Math.floor(this.min2),
               (int)Math.floor(this.min3),
               Math.max(1, (int)Math.ceil(this.max2 - this.min2)),
               Math.max(1, (int)Math.ceil(this.max3 - this.min3))
            )
            .transformEachVertex(this.matrix3x2f2);
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, float value4, float value5, int count, int count2) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).texture(value4, value5).color(count).lineWidth(count2 + 1);
   }

   HalfIconRenderState(Matrix3x2f matrix3x2f, TextureSetup textureSetup) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.textureSetup2 = textureSetup;
   }

   record HalfIconRenderEntry(
      float x0,
      float y0,
      float u0,
      float v0,
      float x1,
      float y1,
      float u1,
      float v1,
      float x2,
      float y2,
      float u2,
      float v2,
      float x3,
      float y3,
      float u3,
      float v3,
      int color
   ) {
   }

   private record HalfIconRenderEntry2(HalfIconDrawData rectangle, List<HalfIconRenderState.HalfIconRenderEntry> quads) {
   }
}
