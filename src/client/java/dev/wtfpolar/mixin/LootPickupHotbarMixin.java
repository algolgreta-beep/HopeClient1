package dev.wtfpolar.mixin;

import net.minecraft.client.gui.hud.InGameHud;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import dev.wtfpolar.module.impl.render.LootPickup;

@Mixin(InGameHud.class)
public class LootPickupHotbarMixin {
    @ModifyArg(method="renderHotbar",at=@At(value="INVOKE",target="Lnet/minecraft/client/gui/hud/InGameHud;renderHotbarItem(Lnet/minecraft/client/gui/DrawContext;IILnet/minecraft/client/render/RenderTickCounter;Lnet/minecraft/entity/player/PlayerEntity;Lnet/minecraft/item/ItemStack;I)V"),index=5)
    private ItemStack apple$delayPickupIcon(ItemStack stack) {
        LootPickup effect=LootPickup.get();
        return effect==null ? stack : effect.displayedHotbarStack(stack);
    }
}
