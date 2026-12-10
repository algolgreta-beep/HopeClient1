package dev.wtfpolar.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.wtfpolar.screen.MainMenuScreen;

@Mixin(InactivityFpsLimiter.class)
public abstract class InactivityFpsLimiterMixin {

    @Inject(method = "update()I", at = @At("HEAD"), cancellable = true)
    private void nightix$unlimitedGuiFps(CallbackInfoReturnable<Integer> cir) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.currentScreen != null && client.isWindowFocused()) {
            cir.setReturnValue(Math.max(60, client.options.getMaxFps().getValue()));
        }
    }
}
