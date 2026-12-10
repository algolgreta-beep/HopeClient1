package dev.wtfpolar.mixin;

import net.minecraft.client.render.WorldRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.module.impl.render.Blizzard;

@Mixin(WorldRenderer.class)
public class WorldRendererWeatherMixin {

    @Inject(method = "renderWeather", at = @At("HEAD"), cancellable = true)
    private void onRenderWeather(CallbackInfo ci) {
        Blizzard blizzard = Blizzard.getInstance();
        if (blizzard != null && blizzard.hidesVanillaWeather()) {
            ci.cancel();
        }
    }
}