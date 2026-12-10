package dev.wtfpolar.effects.pulse.mixin;

import dev.wtfpolar.effects.pulse.KillEffectClient;
import net.minecraft.entity.LivingEntity;
import net.minecraft.network.packet.s2c.play.EntityStatusS2CPacket;
import net.minecraft.network.packet.s2c.play.EntityTrackerUpdateS2CPacket;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.network.packet.s2c.play.EntityDamageS2CPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ClientPlayNetworkHandler.class)
abstract class ClientPacketListenerMixin {
   @Inject(method = "onEntityDamage", at = @At("TAIL"))
   private void killeffectJava$observeDamage(EntityDamageS2CPacket packet, CallbackInfo callback) {
      ClientWorld level = ((ClientPlayNetworkHandler)(Object)this).getWorld();
      if (level != null && level.getEntityById(packet.entityId()) instanceof LivingEntity target) {
         KillEffectClient.onDamageEvent(level, target, packet.createDamageSource(level).getAttacker());
      }
   }

   @Inject(method = "onEntityStatus", at = @At("TAIL"))
   private void killeffectJava$observeDeath(EntityStatusS2CPacket packet, CallbackInfo callback) {
      if (packet.getStatus() == 3) {
         ClientWorld level = ((ClientPlayNetworkHandler)(Object)this).getWorld();
         if (level != null && packet.getEntity(level) instanceof LivingEntity target) {
            KillEffectClient.onDeathEvent(level, target);
         }
      }
   }

   @Inject(method = "onEntityTrackerUpdate", at = @At("TAIL"))
   private void killeffectJava$observeDeathState(EntityTrackerUpdateS2CPacket packet, CallbackInfo callback) {
      ClientWorld level = ((ClientPlayNetworkHandler)(Object)this).getWorld();
      if (level != null && level.getEntityById(packet.id()) instanceof LivingEntity target) {
         KillEffectClient.onEntityData(level, target);
      }
   }
}
