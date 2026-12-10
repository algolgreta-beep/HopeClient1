package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.RectHalfIconRenderer;

import net.minecraft.client.gui.DrawContext;

public record HalfIconDrawData(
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
   String fontName,
   String icon,
   float iconSize,
   int iconColor,
   float spacingX,
   float spacingY,
   float paddingX,
   float paddingY,
   float jitterX,
   float jitterY,
   float rotationMaxDegrees,
   long seed
) {
   public static final float DEFAULT_SMOOTHNESS = 0.0F;
   public static final float DEFAULT_ICON_SIZE = 8.0F;
   public static final float DEFAULT_SPACING = 14.0F;
   public static final float DEFAULT_PADDING = 2.0F;

   public HalfIconDrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      int count,
      String text,
      String text2,
      float value6,
      int count2,
      float value7,
      float value8,
      float value9
   ) {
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
         0.0F,
         text,
         text2,
         value6,
         count2,
         value7,
         value8,
         2.0F,
         2.0F,
         0.0F,
         0.0F,
         value9,
         0L
      );
   }

   public HalfIconDrawData withBackground(int count) {
      return new HalfIconDrawData(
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
         this.fontName,
         this.icon,
         this.iconSize,
         this.iconColor,
         this.spacingX,
         this.spacingY,
         this.paddingX,
         this.paddingY,
         this.jitterX,
         this.jitterY,
         this.rotationMaxDegrees,
         this.seed
      );
   }

   public boolean visible() {
      return this.backgroundVisible() || this.iconsVisible();
   }

   public boolean backgroundVisible() {
      return this.width > 0.0F
         && this.height > 0.0F
         && ((this.colorTopLeft | this.colorTopRight | this.colorBottomRight | this.colorBottomLeft) >>> 24 & 0xFF) > 0;
   }

   public void render(DrawContext drawContext) {
      RectHalfIconRenderer.getInstance().drawOnce(drawContext, this);
   }

   public HalfIconDrawData withPadding(float value, float value2) {
      return new HalfIconDrawData(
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
         this.fontName,
         this.icon,
         this.iconSize,
         this.iconColor,
         this.spacingX,
         this.spacingY,
         value,
         value2,
         this.jitterX,
         this.jitterY,
         this.rotationMaxDegrees,
         this.seed
      );
   }

   public HalfIconDrawData withIcon(int count, float value, float value2, float value3) {
      return new HalfIconDrawData(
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
         this.fontName,
         this.icon,
         value,
         count,
         value2,
         value3,
         this.paddingX,
         this.paddingY,
         this.jitterX,
         this.jitterY,
         this.rotationMaxDegrees,
         this.seed
      );
   }

   public boolean iconsVisible() {
      return this.width > 0.0F
         && this.height > 0.0F
         && this.fontName != null
         && this.icon != null
         && !this.icon.isEmpty()
         && this.iconSize > 0.0F
         && this.iconColor >>> 24 != 0;
   }

   public HalfIconDrawData withRandomization(float value, float value2, float value3, long time) {
      return new HalfIconDrawData(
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
         this.fontName,
         this.icon,
         this.iconSize,
         this.iconColor,
         this.spacingX,
         this.spacingY,
         this.paddingX,
         this.paddingY,
         value2,
         value3,
         value,
         time
      );
   }
}
