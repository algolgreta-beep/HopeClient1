package dev.wtfpolar.mixin;

import net.minecraft.client.option.CloudRenderMode;
import net.minecraft.client.render.CloudRenderer;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.utils.render.ShaderSkyRenderer;

@Mixin(CloudRenderer.class)
public class CloudRendererMixin {

    @Inject(method = "renderClouds", at = @At("HEAD"), cancellable = true)
    private void white$hideClouds(int cloudColor, CloudRenderMode renderMode, float cloudHeight,
                                  Vec3d cameraPos, long time, float tickDelta, CallbackInfo ci) {
        if (ShaderSkyRenderer.isCustomSkyActive()) {
            ci.cancel();
        }
    }
}
