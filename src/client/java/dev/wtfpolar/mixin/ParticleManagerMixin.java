package dev.wtfpolar.mixin;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleManager;
import net.minecraft.particle.ParticleEffect;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.wtfpolar.module.impl.render.Optimka;
import dev.wtfpolar.utils.other.Instance;

@Mixin(ParticleManager.class)
public class ParticleManagerMixin {

    @Inject(
            method = "addParticle(Lnet/minecraft/particle/ParticleEffect;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void optimka$cullParticle(ParticleEffect effect, double x, double y, double z,
                                      double velocityX, double velocityY, double velocityZ,
                                      CallbackInfoReturnable<Particle> cir) {
        Optimka optimka = Instance.get(Optimka.class);
        if (optimka != null && optimka.cullsParticle(x, y, z)) {
            cir.setReturnValue(null);
        }
    }

    @Inject(
            method = "addParticle(Lnet/minecraft/client/particle/Particle;)V",
            at = @At("HEAD"),
            cancellable = true,
            require = 0
    )
    private void optimka$cullSpawnedParticle(Particle particle, CallbackInfo ci) {
        if (particle == null) return;
        Optimka optimka = Instance.get(Optimka.class);
        if (optimka == null) return;
        var box = particle.getBoundingBox();
        double x = (box.minX + box.maxX) * 0.5;
        double y = (box.minY + box.maxY) * 0.5;
        double z = (box.minZ + box.maxZ) * 0.5;
        if (optimka.cullsParticle(x, y, z)) ci.cancel();
    }
}
