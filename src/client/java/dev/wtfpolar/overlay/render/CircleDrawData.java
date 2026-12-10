package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.CircleRenderer;

import net.minecraft.client.gui.DrawContext;

public record CircleDrawData(float x, float y, float radius, float thickness, float smoothness, int color) {
   public static final float DEFAULT_SMOOTHNESS = 0.5F;

   public void render(DrawContext drawContext) {
      CircleRenderer.getInstance().drawOnce(drawContext, this);
   }

   public boolean visible() {
      return this.radius > 0.0F && this.color >>> 24 != 0;
   }

   public CircleDrawData withSmoothness(float value) {
      return new CircleDrawData(this.x, this.y, this.radius, this.thickness, value, this.color);
   }

   public CircleDrawData(float value, float value2, float value3, int count) {
      this(value, value2, value3, 0.0F, 0.5F, count);
   }

   public CircleDrawData withThickness(float value) {
      return new CircleDrawData(this.x, this.y, this.radius, value, this.smoothness, this.color);
   }
}
