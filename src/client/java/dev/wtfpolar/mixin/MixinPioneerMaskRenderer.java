package dev.wtfpolar.mixin;

import net.minecraft.client.render.entity.CowEntityRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.LivingEntityRenderer;
import net.minecraft.client.render.entity.PigEntityRenderer;
import net.minecraft.client.render.entity.SheepEntityRenderer;
import net.minecraft.client.render.entity.feature.FeatureRendererContext;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.cosmetic.PioneerMaskFeatureRenderer;

@Mixin({CowEntityRenderer.class, PigEntityRenderer.class, SheepEntityRenderer.class})
public class MixinPioneerMaskRenderer {

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Inject(method = "<init>", at = @At("TAIL"))
    private void pioneer$addMask(EntityRendererFactory.Context context, CallbackInfo ci) {
        LivingEntityRenderer renderer = (LivingEntityRenderer) (Object) this;
        renderer.addFeature(new PioneerMaskFeatureRenderer((FeatureRendererContext) renderer));
    }
}
