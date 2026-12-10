package dev.wtfpolar.mixin;

import dev.wtfpolar.manager.event_impl.EventJump;
import dev.wtfpolar.manager.event_impl.SwingDurationEvent;
import dev.wtfpolar.module.impl.player.NoDelay;
import dev.wtfpolar.utils.annotation.IMinecraft;
import dev.wtfpolar.utils.math.MathUtil;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.effect.StatusEffect;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffectUtil;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.registry.entry.RegistryEntry;
import org.jetbrains.annotations.Nullable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyConstant;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(LivingEntity.class)
public abstract class LivingEntityMixin implements IMinecraft {
    @Inject(method = "playBlockFallSound", at = @At("HEAD"), cancellable = true)
    private void snowLandingSound(CallbackInfo ci) {
        var atmosphere = dev.wtfpolar.Client.get().moduleManager().get(dev.wtfpolar.module.impl.render.Atmosphere.class);
        var entity = (LivingEntity)(Object)this;
        if (atmosphere != null && atmosphere.replaceSnowStep(entity, entity.getLandingPos(), true)) ci.cancel();
    }

    @Shadow
    public abstract boolean hasStatusEffect(RegistryEntry<StatusEffect> effect);

    @Shadow @Nullable
    public abstract StatusEffectInstance getStatusEffect(RegistryEntry<StatusEffect> effect);

    @ModifyConstant(method = "tickMovement", constant = @Constant(intValue = 10))
    private int modifyJumpTicks(int original) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (self instanceof ClientPlayerEntity) {
            NoDelay noDelay = NoDelay.get();
            if (noDelay != null && noDelay.isEnabled() && noDelay.jump.getValue()) {
                return (int) MathUtil.randomInt(0,3);
            }
        }
        return original;
    }

    @Inject(method = "getHandSwingDuration", at = @At("HEAD"), cancellable = true)
    private void swingProgressHook(CallbackInfoReturnable<Integer> cir) {
        if ((Object) this != mc.player) {
            return;
        }

        SwingDurationEvent event = new SwingDurationEvent();
        event.hook();

        if (event.isCancelled()) {
            float animation = event.getAnimation();
            if (StatusEffectUtil.hasHaste(mc.player)) animation *= (6 - (1 + StatusEffectUtil.getHasteAmplifier(mc.player)));
            else animation *= (hasStatusEffect(StatusEffects.MINING_FATIGUE) ? 6 + (1 + getStatusEffect(StatusEffects.MINING_FATIGUE).getAmplifier()) * 2 : 6);
            cir.setReturnValue((int) animation);
        }
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "jump",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/LivingEntity;getYaw()F"))
    private float apple$jumpBoostYaw(float original) {
        if ((Object) this instanceof ClientPlayerEntity) {
            dev.wtfpolar.module.impl.utils.AetherealHelper h = dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE;
            if (h != null && h.isEnabled() && h.hasSilentRotation()
                    && dev.wtfpolar.module.impl.utils.AetherealHelper.isAetherealActive()) {
                return h.getSilentYaw();
            }
        }
        return original;
    }

    @Inject(method = "jump", at = @At("HEAD"))
    public void jumpYo(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (self instanceof ClientPlayerEntity) {
            new EventJump().hook();
        }
    }

}
