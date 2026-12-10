package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.OutlineDefaultRenderer;

import net.minecraft.client.gui.DrawContext;

public record OutlineDrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   float thickness,
   int colorTopLeft,
   int colorTopRight,
   int colorBottomRight,
   int colorBottomLeft,
   float smoothness,
   float[] scissor
) {
   public static final float DEFAULT_SMOOTHNESS = 0.5F;
   public static final int DEFAULT_COLOR = -1;

   public void render(DrawContext drawContext) {
      OutlineDefaultRenderer.getInstance().drawOnce(drawContext, this);
   }

   public OutlineDrawData withSmoothness(float value) {
      return new OutlineDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.thickness,
         this.colorTopLeft,
         this.colorTopRight,
         this.colorBottomRight,
         this.colorBottomLeft,
         value,
         this.scissor
      );
   }

   public OutlineDrawData(float value, float value2, float value3, float value4, float value5, float value6, int count) {
      this(
         value,
         value2,
         value3,
         value4,
         value5,
         value5,
         value5,
         value5,
         value6,
         count,
         count,
         count,
         count,
         0.5F,
         null
      );
   }

   public OutlineDrawData withColor(int count) {
      return new OutlineDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.thickness,
         count,
         count,
         count,
         count,
         this.smoothness,
         this.scissor
      );
   }

   public OutlineDrawData withScissor(float[] floatArray) {
      return new OutlineDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.thickness,
         this.colorTopLeft,
         this.colorTopRight,
         this.colorBottomRight,
         this.colorBottomLeft,
         this.smoothness,
         floatArray
      );
   }

   public OutlineDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count
   ) {
      this(
         value,
         value2,
         value3,
         value4,
         value5,
         value6,
         value7,
         value8,
         value9,
         count,
         count,
         count,
         count,
         0.5F,
         null
      );
   }

   public boolean visible() {
      int count = this.colorTopLeft | this.colorTopRight | this.colorBottomRight | this.colorBottomLeft;
      return this.width > 0.0F && this.height > 0.0F && this.thickness > 0.0F && count >>> 24 != 0;
   }
}
