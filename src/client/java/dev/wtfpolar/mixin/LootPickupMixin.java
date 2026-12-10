package dev.wtfpolar.mixin;

import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.network.packet.s2c.play.ItemPickupAnimationS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.module.impl.render.LootPickup;

@Mixin(ClientPlayNetworkHandler.class)
public class LootPickupMixin {
    @Inject(method="onItemPickupAnimation",at=@At(value="INVOKE",
            target="Lnet/minecraft/client/world/ClientWorld;getEntityById(I)Lnet/minecraft/entity/Entity;",ordinal=0))
    private void apple$lootPickup(ItemPickupAnimationS2CPacket packet, CallbackInfo ci) {
        LootPickup effect=LootPickup.get();
        if(effect!=null && effect.isEnabled()) effect.onPickup(packet);
    }
}
