package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.BatchedBlurRenderer;

import net.minecraft.client.gui.DrawContext;

public record BlurDrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   float smoothness,
   float blurRadius,
   int colorTopLeft,
   int colorTopRight,
   int colorBottomRight,
   int colorBottomLeft
) {
   public BlurDrawData(
      float value, float value2, float value3, float value4, float value5, float value6, float value7
   ) {
      this(value, value2, value3, value4, value5, value5, value5, value5, value6, value7, -1);
   }

   public BlurDrawData withColor(int count) {
      return this.withColors(count, count, count, count);
   }

   public void render(DrawContext drawContext) {
      BatchedBlurRenderer.getInstance2().drawOnce(drawContext, this);
   }

   public BlurDrawData withColors(int count, int count2, int count3, int count4) {
      return new BlurDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.smoothness,
         this.blurRadius,
         count,
         count2,
         count3,
         count4
      );
   }

   public boolean visible() {
      int count = this.colorTopLeft | this.colorTopRight | this.colorBottomRight | this.colorBottomLeft;
      return this.width > 0.0F && this.height > 0.0F && count >>> 24 != 0 && this.blurRadius > 0.0F;
   }

   public BlurDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      float value10,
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
         value10,
         count,
         count,
         count,
         count
      );
   }

   public int color() {
      return this.colorTopLeft;
   }
}
