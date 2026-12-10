package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.SoftGlowRenderer;

import net.minecraft.client.gui.DrawContext;

public record SoftGlowDrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   int color,
   float softness,
   float intensity,
   float mode,
   float dirX,
   float dirY,
   float dirStrength,
   float falloff
) {
   public static final float MODE_FILL = 0.0F;
   public static final float MODE_RING = 1.0F;
   public static final float DEFAULT_FALLOFF = 2.0F;

   public float pad() {
      return Math.max(this.softness * 4.0F, 2.0F);
   }

   public SoftGlowDrawData asFill() {
      return new SoftGlowDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.softness,
         this.intensity,
         0.0F,
         this.dirX,
         this.dirY,
         this.dirStrength,
         this.falloff
      );
   }

   public boolean visible() {
      return this.width >= 0.0F && this.height >= 0.0F && this.softness > 0.0F && this.intensity > 0.0F && this.color >>> 24 != 0;
   }

   public float extentX() {
      return this.width / 2.0F + this.pad();
   }

   public SoftGlowDrawData(float value, float value2, float value3, float value4, float value5, int count, float value6) {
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
         value6,
         1.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         2.0F
      );
   }

   public SoftGlowDrawData withIntensity(float value) {
      return new SoftGlowDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.softness,
         value,
         this.mode,
         this.dirX,
         this.dirY,
         this.dirStrength,
         this.falloff
      );
   }

   public SoftGlowDrawData asRing() {
      return new SoftGlowDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.softness,
         this.intensity,
         1.0F,
         this.dirX,
         this.dirY,
         this.dirStrength,
         this.falloff
      );
   }

   public SoftGlowDrawData withFalloff(float value) {
      return new SoftGlowDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.softness,
         this.intensity,
         this.mode,
         this.dirX,
         this.dirY,
         this.dirStrength,
         value
      );
   }

   public void render(DrawContext drawContext) {
      SoftGlowRenderer.getInstance().drawOnce(drawContext, this);
   }

   public SoftGlowDrawData withRadii(float value, float value2, float value3, float value4) {
      return new SoftGlowDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         value,
         value2,
         value3,
         value4,
         this.color,
         this.softness,
         this.intensity,
         this.mode,
         this.dirX,
         this.dirY,
         this.dirStrength,
         this.falloff
      );
   }

   public SoftGlowDrawData withSoftness(float value) {
      return new SoftGlowDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         value,
         this.intensity,
         this.mode,
         this.dirX,
         this.dirY,
         this.dirStrength,
         this.falloff
      );
   }

   public float centerX() {
      return this.x + this.width / 2.0F;
   }

   public float extentY() {
      return this.height / 2.0F + this.pad();
   }

   public float centerY() {
      return this.y + this.height / 2.0F;
   }

   public SoftGlowDrawData withDirection(float value, float value2, float value3) {
      return new SoftGlowDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.color,
         this.softness,
         this.intensity,
         this.mode,
         value,
         value2,
         value3,
         this.falloff
      );
   }
}
