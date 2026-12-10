package dev.wtfpolar.mixin;

import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.RenderSetup;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(RenderLayer.class)
public interface RenderLayerInvokerMixin {
   @Invoker("of")
   static RenderLayer apple$of(String name, RenderSetup setup) {
      throw new AssertionError();
   }
}
