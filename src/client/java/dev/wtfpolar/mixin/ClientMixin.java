package dev.wtfpolar.mixin;

import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import dev.wtfpolar.Client;
import dev.wtfpolar.manager.event_impl.EventTick;
import dev.wtfpolar.utils.math.DarkUtils;
import dev.wtfpolar.utils.math.ServerUtil;
import net.fabricmc.api.EnvType;
import net.fabricmc.api.Environment;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.RunArgs;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Environment(EnvType.CLIENT)
@Mixin(MinecraftClient.class)
public class ClientMixin {

    @Inject(method = "handleBlockBreaking", at = @At("HEAD"), cancellable = true)
    private void aethereal$handleBlockBreaking(boolean breaking, CallbackInfo ci) {
        if (dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE != null && dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE.shouldBlockPlayerInteraction()) ci.cancel();
    }

    @Inject(method = "doAttack", at = @At("HEAD"), cancellable = true)
    private void aethereal$doAttack(CallbackInfoReturnable<Boolean> cir) {
        if (dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE != null && dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE.shouldBlockPlayerInteraction()) cir.setReturnValue(false);
    }

    @Inject(method = "doItemUse", at = @At("HEAD"), cancellable = true)
    private void aethereal$doItemUse(CallbackInfo ci) {
        if (dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE != null && dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE.shouldBlockPlayerInteraction()) ci.cancel();
    }

    @Inject(method = "onResolutionChanged", at = @At("TAIL"))
    private void applyDarkMode(CallbackInfo ci) {
        MinecraftClient client = MinecraftClient.getInstance();
        DarkUtils.enableImmersiveDarkMode(client.getWindow().getHandle());
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void publishClientTick(CallbackInfo ci) {
        MinecraftClient client = (MinecraftClient) (Object) this;

        if (client.isPaused()) {
            return;
        }

        ClientPlayerEntity player = client.player;
        ClientWorld world = client.world;
        if (player == null || world == null) {
            return;
        }

        Client.eventHandler().post(new EventTick());
    }

    @Inject(method = "getWindowTitle", at = @At("RETURN"), cancellable = true)
    private void getWindowTitle(CallbackInfoReturnable<String> cir) {

        cir.setReturnValue("Minecraft 1.21.11");

    }

}
