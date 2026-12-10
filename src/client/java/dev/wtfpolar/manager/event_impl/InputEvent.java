package dev.wtfpolar.manager.event_impl;

import dev.wtfpolar.manager.events.CancellableEvent;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import lombok.experimental.FieldDefaults;
import net.minecraft.util.PlayerInput;

@Getter
@Setter
@AllArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE)
public class InputEvent extends CancellableEvent {
    PlayerInput input;

    public void setJumping(boolean jump) {
        input = new PlayerInput(input.forward(), input.backward(), input.left(), input.right(), jump, input.sneak(), input.sprint());
    }

    public void setDirectional(boolean forward, boolean backward, boolean left, boolean right) {
        input = new PlayerInput(forward, backward, left, right, input.jump(), input.sneak(), input.sprint());
    }

    public void inputNone() {
        input = new PlayerInput(false, false, false, false, false, false, false);
    }

    public int forward() {
        return input.forward() ? 1 : input.backward() ? -1 : 0;
    }

    public float sideways() {
        return input.left() ? 1 : input.right() ? -1 : 0;
    }

    public float getForward() {
        return input.forward() ? 1.0F : input.backward() ? -1.0F : 0.0F;
    }

    public void setForward(float forward) {
        setDirectional(forward > 0.0F, forward < 0.0F, input.left(), input.right());
    }

    public float getStrafe() {
        return input.left() ? 1.0F : input.right() ? -1.0F : 0.0F;
    }

    public void setStrafe(float strafe) {
        setDirectional(input.forward(), input.backward(), strafe > 0.0F, strafe < 0.0F);
    }

    public PlayerInput getInput() {
        return input;
    }

    public void setInput(PlayerInput playerInput) {
        this.input = playerInput;
    }
}