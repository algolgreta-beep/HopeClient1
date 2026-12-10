package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.RectDefaultRenderer;

import net.minecraft.client.gui.DrawContext;

public record RectDrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   int colorTopLeft,
   int colorTopRight,
   int colorBottomRight,
   int colorBottomLeft,
   float smoothness,
   float scissorX,
   float scissorY,
   float scissorWidth,
   float scissorHeight,
   float scissorRadiusTopLeft,
   float scissorRadiusTopRight,
   float scissorRadiusBottomRight,
   float scissorRadiusBottomLeft,
   int paletteMode,
   float paletteTint,
   float paletteAlpha
) {
   public static final float DEFAULT_SMOOTHNESS = 0.5F;
   public static final int DEFAULT_COLOR = -1;
   public static final int PALETTE_NONE = 0;
   public static final int PALETTE_VERTICAL = 1;
   public static final int PALETTE_HORIZONTAL = 2;

   public RectDrawData withColor(int count) {
      return new RectDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         count,
         count,
         count,
         count,
         this.smoothness,
         this.scissorX,
         this.scissorY,
         this.scissorWidth,
         this.scissorHeight,
         this.scissorRadiusTopLeft,
         this.scissorRadiusTopRight,
         this.scissorRadiusBottomRight,
         this.scissorRadiusBottomLeft,
         this.paletteMode,
         this.paletteTint,
         this.paletteAlpha
      );
   }

   public boolean visible() {
      if (this.width <= 0.0F || this.height <= 0.0F) {
         return false;
      } else {
         return this.paletteMode != 0
            ? this.paletteAlpha > 0.0F
            : (this.colorTopLeft | this.colorTopRight | this.colorBottomRight | this.colorBottomLeft) >>> 24 != 0;
      }
   }

   public RectDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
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
         count,
         count,
         count,
         count,
         0.5F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0,
         1.0F,
         1.0F
      );
   }

   public void render(DrawContext drawContext) {
      RectDefaultRenderer.getInstance().drawOnce(drawContext, this);
   }

   public RectDrawData(float value, float value2, float value3, float value4, float value5, int count) {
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
         count,
         count,
         count,
         0.5F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0,
         1.0F,
         1.0F
      );
   }

   public RectDrawData withSmoothness(float value) {
      return new RectDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.colorTopLeft,
         this.colorTopRight,
         this.colorBottomRight,
         this.colorBottomLeft,
         value,
         this.scissorX,
         this.scissorY,
         this.scissorWidth,
         this.scissorHeight,
         this.scissorRadiusTopLeft,
         this.scissorRadiusTopRight,
         this.scissorRadiusBottomRight,
         this.scissorRadiusBottomLeft,
         this.paletteMode,
         this.paletteTint,
         this.paletteAlpha
      );
   }

   public RectDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      int count,
      int count2,
      int count3,
      int count4,
      float value9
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
         count2,
         count3,
         count4,
         value9,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0.0F,
         0,
         1.0F,
         1.0F
      );
   }

   public RectDrawData withPaletteGradient(int count, float value, float value2) {
      return new RectDrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.colorTopLeft,
         this.colorTopRight,
         this.colorBottomRight,
         this.colorBottomLeft,
         this.smoothness,
         this.scissorX,
         this.scissorY,
         this.scissorWidth,
         this.scissorHeight,
         this.scissorRadiusTopLeft,
         this.scissorRadiusTopRight,
         this.scissorRadiusBottomRight,
         this.scissorRadiusBottomLeft,
         count,
         value,
         value2
      );
   }
}
