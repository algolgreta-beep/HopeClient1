package dev.wtfpolar.manager.event_impl;

import lombok.Getter;
import lombok.Setter;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Arm;
import net.minecraft.util.Hand;
import dev.wtfpolar.manager.events.CancellableEvent;

@Getter
@Setter
public class HandAnimationEvent extends CancellableEvent {
    private MatrixStack matrices;
    private Hand hand;
    private float swingProgress;
    private float equipProgress;
    private Arm arm;

    public HandAnimationEvent(MatrixStack matrices, Hand hand, float swingProgress,
                              float equipProgress, Arm arm) {
        this.matrices = matrices;
        this.hand = hand;
        this.swingProgress = swingProgress;
        this.equipProgress = equipProgress;
        this.arm = arm;
    }
}
