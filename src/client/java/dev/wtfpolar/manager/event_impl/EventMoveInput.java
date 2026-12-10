package dev.wtfpolar.manager.event_impl;

import dev.wtfpolar.manager.events.CancellableEvent;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;
import net.minecraft.util.PlayerInput;

@Getter
@Setter
@AllArgsConstructor
public class EventMoveInput extends CancellableEvent {
    private PlayerInput input;
    private float forward, strafe;

    private Boolean jumping;
    private Boolean sneaking;
    private Boolean sprinting;

    public void setDirectionalLow(boolean forward, boolean backward, boolean left, boolean right) {
        input = new PlayerInput(forward, backward, left, right, input.jump(), input.sneak(), input.sprint());
    }
}