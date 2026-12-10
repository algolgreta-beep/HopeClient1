package dev.wtfpolar.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.util.Window;
import net.minecraft.client.util.tracy.TracyFrameCapturer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.gui.AppleRuntime;

@Mixin(RenderSystem.class)
public class RenderSystemMixin {

    @Inject(method = "flipFrame", at = @At("HEAD"))
    private static void apple$drawGui(Window window, TracyFrameCapturer capturer, CallbackInfo ci) {
        dev.wtfpolar.menu.AppleGameMenuScreen.drawPresent();
        AppleRuntime.onPresent();
    }
}