package dev.wtfpolar.mixin;

import net.minecraft.client.gui.hud.PlayerListHud;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.wtfpolar.module.impl.render.Globals;
import dev.wtfpolar.cosmetic.GlobalsLogoText;

@Mixin(PlayerListHud.class)
public class GlobalsTabLogoMixin {
    @Unique
    private static boolean apple$isUser(PlayerListEntry entry) {
        return Globals.logoAllowed(entry.getProfile().id());
    }

    @Inject(method = "collectPlayerEntries", at = @At("RETURN"), cancellable = true)
    private void apple$usersFirst(CallbackInfoReturnable<java.util.List<PlayerListEntry>> cir) {
        Globals globals = Globals.get();
        if (globals == null || !globals.isEnabled()) return;
        var sorted = new java.util.ArrayList<>(cir.getReturnValue());
        sorted.sort(java.util.Comparator.comparing(entry -> !apple$isUser(entry)));
        cir.setReturnValue(sorted);
    }

    @Inject(method = "getPlayerName", at = @At("RETURN"), cancellable = true)
    private void apple$markGlobalsUser(PlayerListEntry entry, CallbackInfoReturnable<Text> cir) {
        Globals globals = Globals.get();
        if (globals == null || !globals.isEnabled() || !globals.logoAboveUsers.getValue()) return;
        if (!apple$isUser(entry)) return;
        cir.setReturnValue(GlobalsLogoText.logo().copy()
                .append(cir.getReturnValue().copy()));
    }
}
