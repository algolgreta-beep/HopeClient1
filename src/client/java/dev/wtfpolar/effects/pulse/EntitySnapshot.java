package dev.wtfpolar.effects.pulse;

import net.minecraft.client.render.entity.state.LivingEntityRenderState;
import net.minecraft.client.render.entity.EntityRenderer;

record EntitySnapshot(LivingEntityRenderState state, EntityRenderer<?, ?> renderer, int light) {
   EntitySnapshot(LivingEntityRenderState state) {
      this(state, null, 0);
   }
}
