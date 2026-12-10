package dev.wtfpolar.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.SplashOverlay;
import net.minecraft.resource.ResourceReload;
import net.minecraft.util.Util;
import net.minecraft.util.math.MathHelper;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.menu.AppleSplash;

@Mixin(SplashOverlay.class)
public abstract class SplashOverlayMixin {

    @Shadow @Final private MinecraftClient client;
    @Shadow @Final private ResourceReload reload;
    @Shadow @Final private boolean reloading;
    @Shadow private float progress;
    @Shadow private long reloadCompleteTime;
    @Shadow private long reloadStartTime;

    @Unique private long appleStart = -1L;
    @Unique private static boolean welcomePlayed;

    @Inject(method = "render", at = @At("HEAD"), cancellable = true)
    private void apple$render(DrawContext context, int mouseX, int mouseY, float deltaTicks, CallbackInfo ci) {
        long now = Util.getMeasuringTimeMs();
        if (appleStart == -1L) appleStart = now;
        if (!welcomePlayed) {
            welcomePlayed = true;
            try {
                dev.wtfpolar.utils.other.WelcomeSound.playOnce();
            } catch (Throwable ignored) {
            }
        }
        if (reloading && reloadStartTime == -1L) reloadStartTime = now;

        float done = reloadCompleteTime > -1L ? (now - reloadCompleteTime) / 1000.0F : -1.0F;
        float start = reloadStartTime > -1L ? (now - reloadStartTime) / 500.0F : -1.0F;

        progress = MathHelper.clamp(progress * 0.95F + reload.getProgress() * 0.050000012F, 0.0F, 1.0F);

        if (done >= 1.0F) {
            if (client.currentScreen != null) {
                client.currentScreen.renderWithTooltip(context, 0, 0, deltaTicks);
            } else {
                client.inGameHud.renderDeferredSubtitles();
            }
            context.createNewRootLayer();
            AppleSplash.drawSimple(context, client, 1.0F - MathHelper.clamp(done - 1.0F, 0.0F, 1.0F), progress, now);
        } else if (reloading) {
            if (start < 1.0F) {
                if (client.currentScreen != null) {
                    client.currentScreen.renderWithTooltip(context, mouseX, mouseY, deltaTicks);
                }
                context.createNewRootLayer();
                AppleSplash.drawSimple(context, client, MathHelper.clamp(start, 0.0F, 1.0F), progress, now);
            } else {
                float elapsed = (now - reloadStartTime - 500L) / 1000.0F;
                if (!AppleSplash.drawFull(client, elapsed, progress, now)) {
                    AppleSplash.drawSimple(context, client, 1.0F, progress, now);
                }
            }
        } else {
            RenderSystem.getDevice().createCommandEncoder()
                    .clearColorTexture(client.getFramebuffer().getColorAttachment(), 0xFFF4F8FE);
            if (!AppleSplash.drawFull(client, (now - appleStart) / 1000.0F, progress, now)) {
                AppleSplash.drawSimple(context, client, 1.0F, progress, now);
            }
        }

        if (done >= 2.0F) {
            client.setOverlay(null);
        }
        ci.cancel();
    }
}
