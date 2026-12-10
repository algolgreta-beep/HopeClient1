package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.Outline360Renderer;

import java.util.List;
import net.minecraft.client.gui.DrawContext;

public record Outline360DrawData(
   float x,
   float y,
   float width,
   float height,
   float radiusTopLeft,
   float radiusTopRight,
   float radiusBottomRight,
   float radiusBottomLeft,
   float thickness,
   int defaultColor,
   float smoothness,
   float blendDegrees,
   float angleOffsetDegrees,
   List<ArcColorSpan> ranges
) {
   public static final float DEFAULT_SMOOTHNESS = 0.5F;
   public static final float DEFAULT_BLEND_DEGREES = 14.0F;
   public static final int DEFAULT_COLOR = -13619152;

   public boolean visible() {
      return this.width > 0.0F && this.height > 0.0F && this.thickness > 0.0F && this.defaultColor >>> 24 != 0;
   }

   public Outline360DrawData withBlendDegrees(float value) {
      return new Outline360DrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.thickness,
         this.defaultColor,
         this.smoothness,
         value,
         this.angleOffsetDegrees,
         this.ranges
      );
   }

   public Outline360DrawData withAngleOffset(float value) {
      return new Outline360DrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.thickness,
         this.defaultColor,
         this.smoothness,
         this.blendDegrees,
         value,
         this.ranges
      );
   }

   public void render(DrawContext drawContext) {
      Outline360Renderer.getInstance().drawOnce(drawContext, this);
   }

   public Outline360DrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      float value7,
      float value8,
      float value9,
      int count,
      List<ArcColorSpan> list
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
         0.5F,
         14.0F,
         0.0F,
         list
      );
   }

   public Outline360DrawData withSmoothness(float value) {
      return new Outline360DrawData(
         this.x,
         this.y,
         this.width,
         this.height,
         this.radiusTopLeft,
         this.radiusTopRight,
         this.radiusBottomRight,
         this.radiusBottomLeft,
         this.thickness,
         this.defaultColor,
         value,
         this.blendDegrees,
         this.angleOffsetDegrees,
         this.ranges
      );
   }

   public Outline360DrawData {
      ranges = ranges == null ? List.of() : List.copyOf(ranges);
   }

   public Outline360DrawData(
      float value,
      float value2,
      float value3,
      float value4,
      float value5,
      float value6,
      int count,
      List<ArcColorSpan> list
   ) {
      this(
         value, value2, value3, value4, value5, value5, value5, value5, value6, count, 0.5F, 14.0F, 0.0F, list
      );
   }
}
