package dev.wtfpolar.mixin.overlay;

import dev.wtfpolar.overlay.render.BatchedBlurRenderer;
import dev.wtfpolar.overlay.render.GuiEffectsState;
import net.minecraft.client.render.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
public abstract class OverlayBlurMixin {
   @Inject(method = "renderBlur()V", at = @At("HEAD"), cancellable = true)
   private void apple$overlayStratumBlur(CallbackInfo callbackInfo) {
      if (GuiEffectsState.isFlag()) {
         BatchedBlurRenderer.getInstance2().captureRegion(GuiEffectsState.getMax2(), GuiEffectsState.getMax3());
         BatchedBlurRenderer.getInstance2().captureScene();
         BatchedBlurRenderer.getInstance2().blitCached();
         callbackInfo.cancel();
      } else if (GuiEffectsState.isFlag2()) {
         GuiEffectsState.setFlag2(false);
         BatchedBlurRenderer.getInstance2().captureScene();
         BatchedBlurRenderer.getInstance2().blitCached();
         callbackInfo.cancel();
      }
   }
}
