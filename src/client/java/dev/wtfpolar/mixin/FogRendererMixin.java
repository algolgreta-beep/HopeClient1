package dev.wtfpolar.mixin;

import net.minecraft.client.render.fog.FogRenderer;
import net.minecraft.util.math.MathHelper;
import org.joml.Vector4f;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import dev.wtfpolar.module.impl.render.Blizzard;

@Mixin(FogRenderer.class)
public class FogRendererMixin {

    @ModifyArgs(
            method = "applyFog",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/client/render/fog/FogRenderer;applyFog(Ljava/nio/ByteBuffer;ILorg/joml/Vector4f;FFFFFF)V"
            )
    )
    private void onApplyBlizzardFog(Args args) {
        Blizzard blizzard = Blizzard.getInstance();
        if (blizzard != null && blizzard.isWhiteoutActive()) {
            float fogFactor = blizzard.getStrength();
            if (fogFactor > 0.01F) {
                float maxDist = Math.max(6.0F, blizzard.visibility.getValue());
                float start = Math.max(1.0F, maxDist * 0.05F);
                float end = maxDist;
                float skyEnd = maxDist * 0.6F;
                float cloudEnd = maxDist;

                args.set(3, start);
                args.set(4, end);
                args.set(5, start);
                args.set(6, end);
                args.set(7, skyEnd);
                args.set(8, cloudEnd);

                Vector4f color = args.get(2);
                if (color != null) {
                    int tint = blizzard.flakeColor.getValue() & 0xFFFFFF;
                    float maxCol = Math.max(color.x, Math.max(color.y, color.z));
                    float brightness = MathHelper.clamp(maxCol * 1.6F + 0.15F, 0.0F, 1.0F);
                    float blend = MathHelper.clamp(fogFactor * 0.9F, 0.0F, 1.0F);

                    float tr = (((tint >> 16) & 0xFF) / 255.0F) * brightness;
                    float tg = (((tint >> 8) & 0xFF) / 255.0F) * brightness;
                    float tb = ((tint & 0xFF) / 255.0F) * brightness;

                    color.x = MathHelper.lerp(blend, color.x, tr);
                    color.y = MathHelper.lerp(blend, color.y, tg);
                    color.z = MathHelper.lerp(blend, color.z, tb);
                }
            }
        }
    }
}