package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.ShapeRenderer;

import net.minecraft.client.gui.DrawContext;

public record ShapeDrawData(
   float x,
   float y,
   float width,
   float height,
   float[] spans,
   int spanCount,
   float innerRadius,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   int color,
   float globalAlpha,
   float fresnelPower,
   int fresnelColor,
   float baseAlpha,
   boolean fresnelInvert,
   float fresnelMix,
   float distortStrength,
   float squirt,
   float z,
   float blurRadius,
   int secondColor,
   float colorOffset,
   float leftAligned,
   float bottomAnchored,
   int splitIndex
) {
   private static final float[] NO_SPANS = new float[0];

   public ShapeDrawData withSpans(float[] floatArray, int count, float value) {
      return new ShapeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         floatArray,
         count,
         value,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.globalAlpha,
         this.fresnelPower,
         this.fresnelColor,
         this.baseAlpha,
         this.fresnelInvert,
         this.fresnelMix,
         this.distortStrength,
         this.squirt,
         this.z,
         this.blurRadius,
         this.secondColor,
         this.colorOffset,
         this.leftAligned,
         this.bottomAnchored,
         this.splitIndex
      );
   }

   public ShapeDrawData withAlignment(boolean flag, boolean flag2) {
      return new ShapeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.spans,
         this.spanCount,
         this.innerRadius,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.globalAlpha,
         this.fresnelPower,
         this.fresnelColor,
         this.baseAlpha,
         this.fresnelInvert,
         this.fresnelMix,
         this.distortStrength,
         this.squirt,
         this.z,
         this.blurRadius,
         this.secondColor,
         this.colorOffset,
         flag ? 1.0F : 0.0F,
         flag2 ? 1.0F : 0.0F,
         this.splitIndex
      );
   }

   public boolean visible() {
      return this.width > 0.0F
         && this.height > 0.0F
         && this.globalAlpha > 0.0F
         && (this.baseAlpha > 0.0F || this.fresnelColor >>> 24 != 0 || this.color >>> 24 != 0);
   }

   public ShapeDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      float value6,
      float value7,
      int count2,
      float value8,
      boolean flag,
      float value9,
      float value10,
      float value11,
      float value12
   ) {
      this(
         value,
         value2,
         value3,
         value4,
         NO_SPANS,
         0,
         0.0F,
         value5,
         value5,
         value5,
         value5,
         count,
         value6,
         value7,
         count2,
         value8,
         flag,
         value9,
         value10,
         value11,
         value12,
         30.0F,
         count,
         0.0F,
         1.0F,
         0.0F,
         0
      );
   }

   public ShapeDrawData withBlurRadius(float value) {
      return new ShapeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.spans,
         this.spanCount,
         this.innerRadius,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.globalAlpha,
         this.fresnelPower,
         this.fresnelColor,
         this.baseAlpha,
         this.fresnelInvert,
         this.fresnelMix,
         this.distortStrength,
         this.squirt,
         this.z,
         value,
         this.secondColor,
         this.colorOffset,
         this.leftAligned,
         this.bottomAnchored,
         this.splitIndex
      );
   }

   public void render(DrawContext drawContext) {
      ShapeRenderer.getInstance().drawOnce(drawContext, this);
   }

   public ShapeDrawData withRainbow(float value, float value2) {
      int count = Math.max(0, Math.min(255, Math.round(value * 255.0F)));
      int count2 = Math.max(0, Math.min(255, Math.round(value2 * 255.0F)));
      int count3 = 0xFF000000 | count << 16 | count2 << 8;
      return new ShapeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.spans,
         this.spanCount,
         this.innerRadius,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.globalAlpha,
         this.fresnelPower,
         this.fresnelColor,
         this.baseAlpha,
         this.fresnelInvert,
         this.fresnelMix,
         this.distortStrength,
         this.squirt,
         1.0F,
         this.blurRadius,
         count3,
         this.colorOffset,
         this.leftAligned,
         this.bottomAnchored,
         this.splitIndex
      );
   }

   public ShapeDrawData withSplitIndex(int count) {
      return new ShapeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.spans,
         this.spanCount,
         this.innerRadius,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.globalAlpha,
         this.fresnelPower,
         this.fresnelColor,
         this.baseAlpha,
         this.fresnelInvert,
         this.fresnelMix,
         this.distortStrength,
         this.squirt,
         this.z,
         this.blurRadius,
         this.secondColor,
         this.colorOffset,
         this.leftAligned,
         this.bottomAnchored,
         count
      );
   }

   public ShapeDrawData withSecondColor(int count, float value) {
      return new ShapeDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.spans,
         this.spanCount,
         this.innerRadius,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.globalAlpha,
         this.fresnelPower,
         this.fresnelColor,
         this.baseAlpha,
         this.fresnelInvert,
         this.fresnelMix,
         this.distortStrength,
         this.squirt,
         this.z,
         this.blurRadius,
         count,
         value,
         this.leftAligned,
         this.bottomAnchored,
         this.splitIndex
      );
   }
}
