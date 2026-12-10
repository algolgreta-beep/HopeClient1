package dev.wtfpolar.mixin;

import net.minecraft.resource.Resource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.wtfpolar.utils.enc.AssetCipher;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;

@Mixin(Resource.class)
public abstract class ResourceMixin {

    @Inject(method = "getInputStream", at = @At("RETURN"), cancellable = true)
    private void apple$decrypt(CallbackInfoReturnable<InputStream> cir) throws IOException {
        InputStream in = cir.getReturnValue();
        if (in != null) {
            cir.setReturnValue(AssetCipher.unwrap(in));
        }
    }

    @Inject(method = "getReader", at = @At("RETURN"), cancellable = true)
    private void apple$decryptReader(CallbackInfoReturnable<BufferedReader> cir) throws IOException {

    }
}
