package dev.wtfpolar.mixin.overlay;

import dev.wtfpolar.overlay.module.render.InterfaceModule;
import dev.wtfpolar.overlay.ui.hud.HudElementTypes;
import dev.wtfpolar.overlay.ui.hud.HudManager;
import dev.wtfpolar.overlay.ui.hud.MusicHud;
import dev.wtfpolar.overlay.ui.hud.WatermarkHud;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.screen.ChatScreen;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
public abstract class OverlayChatScreenMixin extends Screen {
   protected OverlayChatScreenMixin(Text text) {
      super(text);
   }

   @Inject(method = "mouseClicked(Lnet/minecraft/client/gui/Click;Z)Z", at = @At("HEAD"), cancellable = true)
   private void apple$overlayDragClick(Click click, boolean doubled, CallbackInfoReturnable<Boolean> cir) {
      boolean newHud = dev.wtfpolar.module.impl.display.hud.Hud.active();
      if (!InterfaceModule.getInstance2().isEnabled() && !newHud) {
         return;
      }
      if (dev.wtfpolar.module.impl.display.hud.HudRender.click(click.x(), click.y(), click.button())) {
         cir.setReturnValue(true);
      } else if (MusicHud.click(click.x(), click.y(), click.button())) {
         cir.setReturnValue(true);
      } else if (HudElementTypes.mouseClicked(click.x(), click.y(), click.button())) {
         cir.setReturnValue(true);
      } else if (WatermarkHud.mouseClicked(click.x(), click.y(), click.button())) {
         cir.setReturnValue(true);
      } else if (HudManager.mouseClicked(click.x(), click.y(), click.button())) {
         cir.setReturnValue(true);
      }
   }

   @Inject(method = "removed()V", at = @At("HEAD"))
   private void apple$overlayDragRemoved(CallbackInfo callbackInfo) {
      WatermarkHud.copyHovered();
      HudManager.cancelDrag();
   }

   @Override
   public boolean mouseReleased(Click click) {
      HudElementTypes.endFrame();
      WatermarkHud.copyHovered();
      HudManager.onMouseRelease(click.button());
      return super.mouseReleased(click);
   }
}
