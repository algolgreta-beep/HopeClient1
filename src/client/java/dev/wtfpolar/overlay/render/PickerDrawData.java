package dev.wtfpolar.overlay.render;

import dev.wtfpolar.overlay.render.PickerRenderer;

import net.minecraft.client.gui.DrawContext;

public record PickerDrawData(float x, float y, float w, float h, int mode, float radius, float smoothness, float alpha, int solidColor, float checkerPx) {
   public void render(DrawContext drawContext) {
      PickerRenderer.getInstance().drawOnce(drawContext, this);
   }

   public static PickerDrawData hue(float value, float value2, float value3, float value4, float value5) {
      return new PickerDrawData(value, value2, value3, value4, 0, value4 * 0.25F, 0.75F, value5, 0, value4);
   }

   public boolean visible() {
      return this.w > 0.0F && this.h > 0.0F && this.alpha > 0.0F;
   }

   public static PickerDrawData alpha(float value, float value2, float value3, float value4, int count, float value5) {
      return new PickerDrawData(
         value, value2, value3, value4, 1, value4 * 0.25F, 0.75F, value5, count, value4 * 0.5F
      );
   }
}
