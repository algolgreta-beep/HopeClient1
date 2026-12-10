package dev.wtfpolar.mixin;

import net.minecraft.client.render.entity.model.PlayerEntityModel;
import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.wtfpolar.module.impl.movement.kodek.KodekRiderState;

@Mixin(PlayerEntityModel.class)
public class KodekPlayerModelMixin {

    @Inject(method = "setAngles(Lnet/minecraft/client/render/entity/state/PlayerEntityRenderState;)V",
            at = @At("TAIL"))
    private void kodek$riderPose(PlayerEntityRenderState state, CallbackInfo ci) {
        if (!((KodekRiderState) state).kodek$isRider()) return;

        PlayerEntityModel model = (PlayerEntityModel) (Object) this;

        model.body.pitch = 0.32f;
        model.body.yaw = 0f;
        model.body.roll = 0f;
        model.head.pitch = -0.18f;

        model.rightArm.pitch = -0.80f;
        model.rightArm.yaw = 0.16f;
        model.rightArm.roll = 0.06f;
        model.leftArm.pitch = -0.80f;
        model.leftArm.yaw = -0.16f;
        model.leftArm.roll = -0.06f;

        model.rightLeg.pitch = -0.85f;
        model.rightLeg.yaw = 0.22f;
        model.rightLeg.roll = 0.06f;
        model.leftLeg.pitch = -0.85f;
        model.leftLeg.yaw = -0.22f;
        model.leftLeg.roll = -0.06f;
    }
}