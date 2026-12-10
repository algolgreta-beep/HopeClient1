package dev.wtfpolar.mixin.overlay;

import dev.wtfpolar.overlay.util.ItemCooldownAccess;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.entity.player.ItemCooldownManager;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemCooldownManager.class)
public abstract class ItemCooldownManagerMixin implements ItemCooldownAccess {
   @Shadow
   private int tick;
   @Shadow
   @Final
   private Map<Identifier, ?> entries;
   @Unique
   private final HashMap<Identifier, Integer> cooldownEndTickByGroup = new HashMap<>();

   @Shadow
   public abstract Identifier getGroup(ItemStack itemStack);

   @Shadow
   public abstract void remove(Identifier identifier);

   @Inject(method = "set(Lnet/minecraft/util/Identifier;I)V", at = @At("HEAD"))
   private void trackCooldownEndTick(Identifier identifier, int count, CallbackInfo callbackInfo) {
      this.cooldownEndTickByGroup.put(identifier, this.tick + count);
   }

   @Inject(method = "remove(Lnet/minecraft/util/Identifier;)V", at = @At("HEAD"))
   private void dropCooldownEndTick(Identifier identifier, CallbackInfo callbackInfo) {
      this.cooldownEndTickByGroup.remove(identifier);
   }

   @Override
   public int remainingCooldownTicks(ItemStack itemStack) {
      Integer integer = this.cooldownEndTickByGroup.get(this.getGroup(itemStack));
      return integer == null ? 0 : Math.max(0, integer - this.tick);
   }

   @Override
   public void wipeAllCooldowns() {
      for (Identifier identifier : new ArrayList<>(this.entries.keySet())) {
         this.remove(identifier);
      }
   }
}
