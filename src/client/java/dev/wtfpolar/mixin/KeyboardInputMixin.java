package dev.wtfpolar.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import dev.wtfpolar.manager.event_impl.EventMoveControl;
import dev.wtfpolar.manager.event_impl.EventMoveInput;
import dev.wtfpolar.manager.event_impl.InputEvent;
import net.minecraft.client.input.Input;
import net.minecraft.client.input.KeyboardInput;
import net.minecraft.client.option.GameOptions;
import net.minecraft.util.PlayerInput;
import net.minecraft.util.math.Vec2f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardInput.class)
public abstract class KeyboardInputMixin extends Input {

    @ModifyExpressionValue(method = "tick", at = @At(value = "NEW", target = "(ZZZZZZZ)Lnet/minecraft/util/PlayerInput;"))
    private PlayerInput tickHook(PlayerInput original) {
        InputEvent event = new InputEvent(original);
        event.hook();
        return event.getInput() != null ? event.getInput() : original;
    }
    @Shadow
    @Final
    private GameOptions settings;

    @Unique
    private float abobaGetMovementMultiplier(boolean positive, boolean negative) {
        if (positive == negative) {
            return 0.0F;
        } else {
            return positive ? 1.0F : -1.0F;
        }
    }

    @Inject(method = "tick",at = @At(value = "FIELD", target = "Lnet/minecraft/client/input/KeyboardInput;playerInput:Lnet/minecraft/util/PlayerInput;",ordinal = 0, shift = At.Shift.AFTER), cancellable = true)
    public void injectInputEvent(CallbackInfo ci) {

        EventMoveInput event = new EventMoveInput(this.playerInput,
                abobaGetMovementMultiplier(this.playerInput.forward(), this.playerInput.backward()),
                abobaGetMovementMultiplier(this.playerInput.left(), this.playerInput.right()),
                null, null, null
        );
        event.hook();

        if (event.isCancelled()) return;

        float forward = event.getForward();
        float strafe = event.getStrafe();
        boolean jump = event.getJumping() != null ? event.getJumping() : this.settings.jumpKey.isPressed();
        boolean sneak = event.getSneaking() != null ? event.getSneaking() : this.settings.sneakKey.isPressed();
        boolean sprint = event.getSprinting() != null ? event.getSprinting() : this.settings.sprintKey.isPressed();
        if (event.getInput() != null && dev.wtfpolar.module.impl.utils.AetherealHelper.isAetherealActive()) {
            net.minecraft.util.PlayerInput bInput = event.getInput();
            jump = bInput.jump();
            sneak = bInput.sneak() || sneak;
            sprint = bInput.sprint();
        }

        EventMoveControl moveControl = new EventMoveControl(
                forward > 0, strafe > 0,
                forward < 0, strafe < 0,
                jump, sneak
        );
        moveControl.hook();

        if (moveControl.isCancelled()) {
            this.movementVector = Vec2f.ZERO;
            this.playerInput = new PlayerInput(false, false, false, false, false, true, false);
            ci.cancel();
            return;
        }

        float finalForward = (moveControl.isForward() ? 1.0F : 0.0F) - (moveControl.isBackward() ? 1.0F : 0.0F);

        float finalStrafe = (moveControl.isLeft() ? 1.0F : 0.0F) - (moveControl.isRight() ? 1.0F : 0.0F);
        this.movementVector = new Vec2f(finalStrafe, finalForward).normalize();
        this.playerInput = new PlayerInput(
                moveControl.isForward(),
                moveControl.isBackward(),
                moveControl.isLeft(),
                moveControl.isRight(),
                moveControl.isJump(),
                moveControl.isShift(),
                sprint
        );
        ci.cancel();
    }
}
