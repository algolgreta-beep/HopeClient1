package dev.wtfpolar.mixin;

import net.minecraft.client.MinecraftClient;
import net.minecraft.entity.player.PlayerSkinType;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.math.RotationAxis;
import net.minecraft.client.util.math.MatrixStack;
import dev.wtfpolar.alt.SkinManager;
import dev.wtfpolar.module.impl.movement.Kodek;
import dev.wtfpolar.module.impl.movement.kodek.KodekRiderState;
import dev.wtfpolar.module.impl.render.NameTag;
import dev.wtfpolar.utils.render.ChinaHatFeatureRenderer;
import dev.wtfpolar.utils.render.NewYearHatFeatureRenderer;
import net.minecraft.client.render.entity.EntityRendererFactory;
import net.minecraft.client.render.entity.PlayerEntityRenderer;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import net.minecraft.entity.PlayerLikeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Optional;

@Mixin(PlayerEntityRenderer.class)
public class MixinPlayerEntityRenderer {

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
    private void aethereal$silentRotation(PlayerLikeEntity entity, PlayerEntityRenderState playerState, float tickDelta, CallbackInfo ci) {
        dev.wtfpolar.module.impl.utils.AetherealHelper aethereal = dev.wtfpolar.module.impl.utils.AetherealHelper.INSTANCE;
        if (aethereal == null || entity != MinecraftClient.getInstance().player || !aethereal.hasSilentRotation()) return;
        float targetHeadYaw = aethereal.getRenderHeadYaw(tickDelta);
        float targetBodyYaw = aethereal.getRenderBodyYaw(tickDelta);
        float targetPitch = aethereal.getRenderPitch(tickDelta);
        float yawOffset = net.minecraft.util.math.MathHelper.wrapDegrees(targetHeadYaw - targetBodyYaw);
        if (yawOffset < -85.0F) { yawOffset = -85.0F; targetBodyYaw = targetHeadYaw - yawOffset; }
        else if (yawOffset > 85.0F) { yawOffset = 85.0F; targetBodyYaw = targetHeadYaw - yawOffset; }
        playerState.bodyYaw = targetBodyYaw;
        playerState.relativeHeadYaw = yawOffset;
        playerState.pitch = targetPitch;
    }

    @SuppressWarnings("unchecked")
    @Inject(method = "<init>", at = @At("TAIL"))
    private void onInit(EntityRendererFactory.Context ctx, boolean slim, CallbackInfo ci) {
        PlayerEntityRenderer renderer = (PlayerEntityRenderer) (Object) this;
        renderer.addFeature(new ChinaHatFeatureRenderer(renderer));
        renderer.addFeature(new NewYearHatFeatureRenderer(renderer));
    }
    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
    private void onUpdateRenderState(PlayerLikeEntity player, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        MinecraftClient mc = MinecraftClient.getInstance();
        if (player == mc.player && mc.getSession() != null) {
            SkinManager.Custom custom = SkinManager.get(mc.getSession().getUsername());
            if (custom != null) {
                Optional<AssetInfo.TextureAssetInfo> body = custom.skin() == null
                        ? Optional.empty() : Optional.of(new AssetInfo.TextureAssetInfo(custom.skin()));
                Optional<AssetInfo.TextureAssetInfo> cape = custom.cape() == null
                        ? Optional.empty() : Optional.of(new AssetInfo.TextureAssetInfo(custom.cape()));
                Optional<PlayerSkinType> model = custom.skin() == null
                        ? Optional.empty() : Optional.of(custom.model());
                if ((body.isPresent() || cape.isPresent()) && state.skinTextures != null) {
                    state.skinTextures = state.skinTextures.withOverride(
                            SkinTextures.SkinOverride.create(body, cape, Optional.empty(), model));
                }
            }
        }

        if (!NameTag.hidesVanilla()) return;
        state.playerName = null;
        state.displayName = null;
    }

    @Inject(method = "updateRenderState(Lnet/minecraft/entity/PlayerLikeEntity;Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;F)V", at = @At("TAIL"))
    private void kodek$updateRider(PlayerLikeEntity player, PlayerEntityRenderState state, float tickDelta, CallbackInfo ci) {
        KodekRiderState rider = (KodekRiderState) state;
        Kodek kodek = Kodek.INSTANCE;
        boolean active = kodek != null && kodek.riding() && player == MinecraftClient.getInstance().player;
        rider.kodek$setRider(active);
        rider.kodek$setSelf(active);
        if (active) {
            rider.kodek$setPose(kodek.pitch(), kodek.roll(), kodek.steering());
        }
    }

    @Inject(method = "setupTransforms(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;FF)V", at = @At("TAIL"))
    private void kodek$setupRider(PlayerEntityRenderState state, MatrixStack matrices, float bodyYaw, float tickDelta, CallbackInfo ci) {
        KodekRiderState rider = (KodekRiderState) state;
        if (!rider.kodek$isRider()) return;

        float seat = Kodek.INSTANCE.seatHeight();
        float pitch = rider.kodek$pitch();
        float roll = rider.kodek$roll();

        matrices.translate(0f, seat, 0f);

        if (pitch != 0f) {
            float pivotZ = pitch > 0f ? 0.74f : -0.74f;
            matrices.translate(0f, 0f, pivotZ);
            matrices.multiply(RotationAxis.POSITIVE_X.rotationDegrees(pitch));
            matrices.translate(0f, 0f, -pivotZ);
        }
        if (roll != 0f) {
            matrices.multiply(RotationAxis.POSITIVE_Z.rotationDegrees(-roll));
        }
    }

}
