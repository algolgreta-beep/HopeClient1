package dev.wtfpolar.overlay.render;

import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.registry.entry.RegistryEntry;

public record EffectIconDraw(RegistryEntry<StatusEffect> effect, float x, float y, float size, int color) {
   public static final int DEFAULT_COLOR = -1;

   public EffectIconDraw(StatusEffectInstance statusEffectInstance, float value, float value2, float value3, int count) {
      this(statusEffectInstance == null ? null : statusEffectInstance.getEffectType(), value, value2, value3, count);
   }

   public EffectIconDraw(RegistryEntry<StatusEffect> registryEntry, float value, float value2, float value3) {
      this(registryEntry, value, value2, value3, -1);
   }

   public EffectIconDraw(StatusEffectInstance statusEffectInstance, float value, float value2, float value3) {
      this(statusEffectInstance == null ? null : statusEffectInstance.getEffectType(), value, value2, value3, -1);
   }

   public boolean visible() {
      return this.effect != null && this.effect.hasKeyAndValue() && this.size > 0.0F && (this.color >>> 24 & 0xFF) > 0;
   }
}
