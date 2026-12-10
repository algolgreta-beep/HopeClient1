package dev.wtfpolar.mixin;

import net.minecraft.network.handler.PacketInflater;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import dev.wtfpolar.utils.network.PacketInflation;

import java.nio.ByteBuffer;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

@Mixin(PacketInflater.class)
public class PacketInflaterMixin {
    @Redirect(method = "inflate", at = @At(value = "INVOKE",
            target = "Ljava/util/zip/Inflater;inflate(Ljava/nio/ByteBuffer;)I"))
    private int apple$finishInflation(Inflater inflater, ByteBuffer output) throws DataFormatException {
        return PacketInflation.inflateFully(inflater, output);
    }
}
