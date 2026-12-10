package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.GlowCompositeRenderer;

import net.minecraft.client.gui.DrawContext;

public record GlowCompositeDrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   int color,
   float intensity,
   float blurRadius,
   float alpha,
   int secondColor,
   float colorOffset,
   float[] spans,
   int spanCount,
   float leftAligned,
   float bottomAnchored,
   int splitIndex
) {
   public GlowCompositeDrawData withSecondColor(int count, float value) {
      return new GlowCompositeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.intensity,
         this.blurRadius,
         this.alpha,
         count,
         value,
         this.spans,
         this.spanCount,
         this.leftAligned,
         this.bottomAnchored,
         this.splitIndex
      );
   }

   public GlowCompositeDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float[] floatArray,
      int count,
      float value5,
      float value6,
      float value7
   ) {
      this(
         value,
         value2,
         value3,
         value4,
         radiusValue(floatArray, 0),
         radiusValue(floatArray, 1),
         radiusValue(floatArray, 2),
         radiusValue(floatArray, 3),
         count,
         value5,
         value6,
         value7,
         count,
         0.0F,
         null,
         0,
         1.0F,
         0.0F,
         0
      );
   }

   public float effectivePad() {
      return Math.max(this.blurRadius, 6.0F);
   }

   public void render(DrawContext drawContext) {
      GlowCompositeRenderer.getInstance2().drawOnce(drawContext, this);
   }

   public GlowCompositeDrawData withBoxesMode() {
      return new GlowCompositeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.intensity,
         this.blurRadius,
         this.alpha,
         this.secondColor,
         this.colorOffset,
         this.spans,
         this.spanCount,
         -1.0F,
         this.bottomAnchored,
         this.splitIndex
      );
   }

   public boolean visible() {
      return this.width > 0.0F && this.height > 0.0F && this.alpha > 0.0F && this.intensity > 0.0F && this.color >>> 24 != 0;
   }

   private static float radiusValue(float[] floatArray, int count) {
      return floatArray != null && count >= 0 && count < floatArray.length ? floatArray[count] : 0.0F;
   }

   public GlowCompositeDrawData withAlignment(boolean flag, boolean flag2) {
      return new GlowCompositeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.intensity,
         this.blurRadius,
         this.alpha,
         this.secondColor,
         this.colorOffset,
         this.spans,
         this.spanCount,
         flag ? 1.0F : 0.0F,
         flag2 ? 1.0F : 0.0F,
         this.splitIndex
      );
   }

   public GlowCompositeDrawData(float value, float value2, float value3, float value4, float value5, int count, float value6) {
      this(
         value,
         value2,
         value3,
         value4,
         value5,
         value5,
         value5,
         value5,
         count,
         1.0F,
         16.0F,
         value6,
         count,
         0.0F,
         null,
         0,
         1.0F,
         0.0F,
         0
      );
   }

   public GlowCompositeDrawData withSplitIndex(int count) {
      return new GlowCompositeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.intensity,
         this.blurRadius,
         this.alpha,
         this.secondColor,
         this.colorOffset,
         this.spans,
         this.spanCount,
         this.leftAligned,
         this.bottomAnchored,
         count
      );
   }

   public GlowCompositeDrawData withSpans(float[] floatArray, int count) {
      return new GlowCompositeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.intensity,
         this.blurRadius,
         this.alpha,
         this.secondColor,
         this.colorOffset,
         floatArray,
         count,
         this.leftAligned,
         this.bottomAnchored,
         this.splitIndex
      );
   }
}
