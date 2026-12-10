package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.MenuGridDrawData;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.ScreenRect;
import net.minecraft.client.gui.render.state.SimpleGuiElementRenderState;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.texture.TextureSetup;
import org.joml.Matrix3x2f;

final class MenuGridRenderState implements SimpleGuiElementRenderState {
   private final Matrix3x2f matrix3x2f2;
   private final ScreenRect screenRect2;
   private final List<MenuGridDrawData> menuGridDrawDatas = new ArrayList<>(2);
   private float min2 = Float.MAX_VALUE;
   private float min3 = Float.MAX_VALUE;
   private float max2 = -Float.MAX_VALUE;
   private float max3 = -Float.MAX_VALUE;

   @Override
   public void setupVertices(VertexConsumer vertexConsumer) {
      for (MenuGridDrawData menuGridDrawData : this.menuGridDrawDatas) {
         int count = MenuGridRenderer.getInstance().enqueue(menuGridDrawData);
         if (count >= 0) {
            this.vertex(vertexConsumer, menuGridDrawData.x(), menuGridDrawData.y(), 0.0F, 0.0F, menuGridDrawData.color(), count);
            this.vertex(vertexConsumer, menuGridDrawData.x(), menuGridDrawData.y() + menuGridDrawData.height(), 0.0F, 1.0F, menuGridDrawData.color(), count);
            this.vertex(
               vertexConsumer, menuGridDrawData.x() + menuGridDrawData.width(), menuGridDrawData.y() + menuGridDrawData.height(), 1.0F, 1.0F, menuGridDrawData.color(), count
            );
            this.vertex(vertexConsumer, menuGridDrawData.x() + menuGridDrawData.width(), menuGridDrawData.y(), 1.0F, 0.0F, menuGridDrawData.color(), count);
         }
      }
   }

   MenuGridRenderState(Matrix3x2f matrix3x2f, ScreenRect screenRect) {
      this.matrix3x2f2 = new Matrix3x2f(matrix3x2f);
      this.screenRect2 = screenRect;
   }

   @Override
   public TextureSetup textureSetup() {
      return TextureSetup.empty();
   }

   private void vertex(VertexConsumer vertexConsumer, float value2, float value3, float value4, float value5, int count, int count2) {
      vertexConsumer.vertex(this.matrix3x2f2, value2, value3).texture(value4, value5).color(count).lineWidth(count2 + 1);
   }

   @Override
   public ScreenRect bounds() {
      if (this.screenRect2 != null) {
         return this.screenRect2;
      } else {
         return this.menuGridDrawDatas.isEmpty()
            ? new ScreenRect(0, 0, 1, 1)
            : new ScreenRect(
                  (int)Math.floor(this.min2),
                  (int)Math.floor(this.min3),
                  Math.max(1, (int)Math.ceil(this.max2 - this.min2)),
                  Math.max(1, (int)Math.ceil(this.max3 - this.min3))
               )
               .transformEachVertex(this.matrix3x2f2);
      }
   }

   @Override
   public ScreenRect scissorArea() {
      return this.screenRect2;
   }

   @Override
   public RenderPipeline pipeline() {
      return MenuGridRenderer.value;
   }

   void add(MenuGridDrawData menuGridDrawData) {
      this.menuGridDrawDatas.add(menuGridDrawData);
      this.min2 = Math.min(this.min2, menuGridDrawData.x());
      this.min3 = Math.min(this.min3, menuGridDrawData.y());
      this.max2 = Math.max(this.max2, menuGridDrawData.x() + menuGridDrawData.width());
      this.max3 = Math.max(this.max3, menuGridDrawData.y() + menuGridDrawData.height());
   }
}
