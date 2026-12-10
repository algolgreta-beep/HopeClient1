package dev.wtfpolar.overlay.util;

import dev.wtfpolar.overlay.util.GlintMode;

public record ItemDrawOptions(float alpha, int color, GlintMode glintMode, boolean showCount, boolean showDurability, float glintStrength) {
   private static final ItemDrawOptions DEFAULTS = new ItemDrawOptions(1.0F, -1, GlintMode.AUTO, true, true, 0.62F);

   private static float clamp(float value, float value2, float value3) {
      return Math.max(value2, Math.min(value3, value));
   }

   public static ItemDrawOptions noDecorations(float value) {
      return DEFAULTS.alpha(value).count(false).durability(false);
   }

   private static int normalizeColor(int count2) {
      return (count2 & 0xFF000000) == 0 && (count2 & 16777215) != 0 ? count2 | 0xFF000000 : count2;
   }

   public ItemDrawOptions glintStrength(float value) {
      return new ItemDrawOptions(this.alpha, this.color, this.glintMode, this.showCount, this.showDurability, value);
   }

   public ItemDrawOptions count(boolean flag) {
      return new ItemDrawOptions(this.alpha, this.color, this.glintMode, flag, this.showDurability, this.glintStrength);
   }

   public ItemDrawOptions alpha(float value) {
      return new ItemDrawOptions(value, this.color, this.glintMode, this.showCount, this.showDurability, this.glintStrength);
   }

   public ItemDrawOptions {
      alpha = clamp(alpha, 0.0F, 1.0F);
      color = normalizeColor(color);
      glintMode = glintMode == null ? GlintMode.AUTO : glintMode;
      glintStrength = clamp(glintStrength, 0.0F, 1.0F);
   }

   public ItemDrawOptions glint(GlintMode newGlintMode) {
      return new ItemDrawOptions(this.alpha, this.color, newGlintMode, this.showCount, this.showDurability, this.glintStrength);
   }

   public ItemDrawOptions durability(boolean flag) {
      return new ItemDrawOptions(this.alpha, this.color, this.glintMode, this.showCount, flag, this.glintStrength);
   }

   public static ItemDrawOptions decorated(float value) {
      return DEFAULTS.alpha(value).count(true).durability(true);
   }

   public static ItemDrawOptions defaults() {
      return DEFAULTS;
   }

   public ItemDrawOptions color(int count2) {
      return new ItemDrawOptions(this.alpha, count2, this.glintMode, this.showCount, this.showDurability, this.glintStrength);
   }
}
