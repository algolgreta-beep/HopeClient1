package dev.wtfpolar.effects.pulse.mixin;

import dev.wtfpolar.effects.pulse.KillEffectClient;
import net.minecraft.entity.Entity;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(EntityRenderManager.class)
abstract class EntityRenderDispatcherMixin {
   @Inject(method = "shouldRender(Lnet/minecraft/Entity;Lnet/minecraft/Frustum;DDD)Z", at = @At("RETURN"), cancellable = true)
   private void killeffectJava$hideReplacedEntity(Entity entity, Frustum frustum, double x, double y, double z, CallbackInfoReturnable<Boolean> callback) {
      if (callback.getReturnValueZ() && KillEffectClient.hidesVanillaEntity(entity)) {
         callback.setReturnValue(false);
      }
   }
}
