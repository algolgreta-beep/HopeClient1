package dev.wtfpolar.mixin;

import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.entity.EntityRenderManager;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.wtfpolar.module.impl.render.Optimka;
import dev.wtfpolar.utils.other.Instance;

@Mixin(EntityRenderManager.class)
public class EntityRenderManagerMixin {

    @Inject(method = "shouldRender", at = @At("RETURN"), cancellable = true, require = 0)
    private void optimka$cullEntity(Entity entity, Frustum frustum, double x, double y, double z,
                                    CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValue()) return;
        Optimka optimka = Instance.get(Optimka.class);
        if (optimka != null && optimka.cullsEntity(entity, x, y, z)) {
            cir.setReturnValue(false);
        }
    }
}
