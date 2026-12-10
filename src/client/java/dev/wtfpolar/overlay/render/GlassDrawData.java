package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.GlassRenderer;

import net.minecraft.client.gui.DrawContext;

public record GlassDrawData(
   float x,
   float y,
   float width,
   float height,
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
   int splitIndex
) {
   private static float radiusValue(float[] floatArray, int count) {
      return floatArray != null && count >= 0 && count < floatArray.length ? floatArray[count] : 0.0F;
   }

   public GlassDrawData withBlurRadius(float value) {
      return new GlassDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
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
         this.colorOffset
      );
   }

   public GlassDrawData withRainbow(float value, float value2) {
      int count = Math.max(0, Math.min(255, Math.round(value * 255.0F)));
      int count2 = Math.max(0, Math.min(255, Math.round(value2 * 255.0F)));
      int count3 = 0xFF000000 | count << 16 | count2 << 8;
      return new GlassDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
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
         this.colorOffset
      );
   }

   public GlassDrawData withSplitIndex(int count) {
      return new GlassDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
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
         count
      );
   }

   public GlassDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      float value9,
      float value10,
      int count2,
      float value11,
      boolean flag,
      float value12,
      float value13,
      float value14,
      float value15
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
         count,
         value9,
         value10,
         count2,
         value11,
         flag,
         value12,
         value13,
         value14,
         value15,
         30.0F,
         count,
         0.0F
      );
   }

   public void render(DrawContext drawContext) {
      GlassRenderer.getInstance().drawOnce(drawContext, this);
   }

   public GlassDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      float value9,
      float value10,
      int count2,
      float value11,
      boolean flag,
      float value12,
      float value13,
      float value14,
      float value15,
      float value16,
      int count3,
      float value17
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
         count,
         value9,
         value10,
         count2,
         value11,
         flag,
         value12,
         value13,
         value14,
         value15,
         value16,
         count3,
         value17,
         0
      );
   }

   public GlassDrawData withSecondColor(int count, float value) {
      return new GlassDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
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
         value
      );
   }

   public GlassDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float[] floatArray,
      int count,
      float value5,
      float value6,
      int count2,
      float value7,
      boolean flag,
      float value8,
      float value9,
      float value10,
      float value11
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
         count2,
         value7,
         flag,
         value8,
         value9,
         value10,
         value11
      );
   }

   public boolean visible() {
      return this.width > 0.0F
         && this.height > 0.0F
         && this.globalAlpha > 0.0F
         && (this.baseAlpha > 0.0F || this.fresnelColor >>> 24 != 0 || this.color >>> 24 != 0);
   }
}
