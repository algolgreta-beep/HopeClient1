package dev.wtfpolar.mixin;

import net.minecraft.client.render.SkyRendering;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.world.MoonPhase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.utils.render.ShaderSkyRenderer;

@Mixin(SkyRendering.class)
public class SkyRenderingMixin {

    @Inject(method = "renderCelestialBodies", at = @At("HEAD"), cancellable = true)
    private void white$hideCelestialBodies(MatrixStack matrices, float sunAngle, float moonAngle, float starAngle,
                                           MoonPhase moonPhase, float rainGradient, float starBrightness, CallbackInfo ci) {
        if (ShaderSkyRenderer.isCustomSkyActive()) {
            ci.cancel();
        }
    }

    @Inject(method = "renderGlowingSky", at = @At("HEAD"), cancellable = true)
    private void white$hideSunriseGlow(MatrixStack matrices, float sunAngle, int color, CallbackInfo ci) {
        if (ShaderSkyRenderer.isCustomSkyActive()) {
            ci.cancel();
        }
    }
}
