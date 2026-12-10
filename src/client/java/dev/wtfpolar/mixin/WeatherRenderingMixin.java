package dev.wtfpolar.mixin;

import net.minecraft.client.render.Camera;
import net.minecraft.client.render.WeatherRendering;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.ParticlesMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.module.impl.render.Blizzard;

@Mixin(WeatherRendering.class)
public class WeatherRenderingMixin {

    @Inject(method = "addParticlesAndSound", at = @At("HEAD"), cancellable = true)
    private void onAddParticlesAndSound(ClientWorld world, Camera camera, int ticks, ParticlesMode particlesMode, int weatherRadius, CallbackInfo ci) {
        Blizzard blizzard = Blizzard.getInstance();
        if (blizzard != null && blizzard.hidesVanillaWeather()) {
            ci.cancel();
        }
    }
}