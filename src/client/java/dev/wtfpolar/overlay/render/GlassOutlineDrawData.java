package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.OutlineGlassRenderer;

import net.minecraft.client.gui.DrawContext;

public record GlassOutlineDrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   float thickness,
   int color,
   float globalAlpha,
   float fresnelPower,
   int fresnelColor,
   float baseAlpha,
   boolean fresnelInvert,
   float fresnelMix,
   float distortStrength,
   float squirt,
   float smoothness,
   float z
) {
   public static final float DEFAULT_SMOOTHNESS = 0.5F;

   public boolean visible() {
      return this.width > 0.0F
         && this.height > 0.0F
         && this.thickness > 0.0F
         && this.globalAlpha > 0.0F
         && (this.color >>> 24 != 0 || this.baseAlpha > 0.0F || this.fresnelColor >>> 24 != 0);
   }

   public GlassOutlineDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float[] floatArray,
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
         radiusValue(floatArray, 0),
         radiusValue(floatArray, 1),
         radiusValue(floatArray, 2),
         radiusValue(floatArray, 3),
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
         0.5F,
         value12
      );
   }

   private static float radiusValue(float[] floatArray, int count) {
      return floatArray != null && count >= 0 && count < floatArray.length ? floatArray[count] : 0.0F;
   }

   public void render(DrawContext drawContext) {
      OutlineGlassRenderer.getInstance().drawOnce(drawContext, this);
   }
}
