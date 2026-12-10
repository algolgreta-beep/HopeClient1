package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.IconDrawData;
import dev.wtfpolar.overlay.render.TextureReference;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class IconRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final TextureReference textureReference;
   private final List<IconDrawData> iconDrawDatas = new ArrayList<>(16);
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      for (IconDrawData iconDrawData : this.iconDrawDatas) {
         float x2 = iconDrawData.x();
         float y2 = iconDrawData.y();
         float x3 = iconDrawData.x() + iconDrawData.size();
         float y3 = iconDrawData.y() + iconDrawData.size();
         int color2 = iconDrawData.color();
         this.vertex(vertexConsumer, x2, y2, iconDrawData.u0(), iconDrawData.v0(), color2);
         this.vertex(vertexConsumer, x2, y3, iconDrawData.u0(), iconDrawData.v1(), color2);
         this.vertex(vertexConsumer, x3, y3, iconDrawData.u1(), iconDrawData.v1(), color2);
         this.vertex(vertexConsumer, x3, y2, iconDrawData.u1(), iconDrawData.v0(), color2);
      }
   }

   @Override
   public ScreenRect scissorArea() {
      return null;
   }

   private void vertex(VertexConsumer vertexConsumer, float value, float value3, float value4, float value5, int count) {
      vertexConsumer.vertex(this.matrix3x2f2, value, value3).texture(value4, value5).color(count);
   }

   @Override
   public RenderPipeline pipeline() {
      return EffectIconRenderer.value2;
   }

   void add(IconDrawData iconDrawData) {
      this.iconDrawDatas.add(iconDrawData);
      this.min2 = Math.min(this.min2, iconDrawData.x());
      this.min3 = Math.min(this.min3, iconDrawData.y());
      this.max2 = Math.max(this.max2, iconDrawData.x() + iconDrawData.size());
      this.max3 = Math.max(this.max3, iconDrawData.y() + iconDrawData.size());
   }

   @Override
   public TextureSetup textureSetup() {
      return this.textureReference.setup();
   }

   @Override
   public ScreenRect bounds() {
      if (this.iconDrawDatas.isEmpty()) {
         return new ScreenRect(0, 0, 1, 1);
      }

      int count = (int)Math.floor(this.min2);
      int count2 = (int)Math.floor(this.min3);
      int count3 = Math.max(1, (int)Math.ceil(this.max2 - this.min2));
      int count4 = Math.max(1, (int)Math.ceil(this.max3 - this.min3));
      return new ScreenRect(count, count2, count3, count4).transformEachVertex(this.matrix3x2f2);
   }

   IconRenderState(Matrix3x2f matrix3x2f, TextureReference initialTextureReference) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.textureReference = initialTextureReference;
   }
}
