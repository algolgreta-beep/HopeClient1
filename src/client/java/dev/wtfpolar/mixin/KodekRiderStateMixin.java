package dev.wtfpolar.mixin;

import net.minecraft.client.render.entity.state.PlayerEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import dev.wtfpolar.module.impl.movement.kodek.KodekRiderState;

@Mixin(PlayerEntityRenderState.class)
public class KodekRiderStateMixin implements KodekRiderState {

    @Unique
    private boolean kodek$rider;

    @Unique
    private boolean kodek$self;

    @Unique
    private float kodek$pitch;

    @Unique
    private float kodek$roll;

    @Unique
    private float kodek$steer;

    @Override
    public boolean kodek$isRider() {
        return kodek$rider;
    }

    @Override
    public void kodek$setRider(boolean value) {
        kodek$rider = value;
    }

    @Override
    public boolean kodek$self() {
        return kodek$self;
    }

    @Override
    public void kodek$setSelf(boolean value) {
        kodek$self = value;
    }

    @Override
    public float kodek$pitch() {
        return kodek$pitch;
    }

    @Override
    public float kodek$roll() {
        return kodek$roll;
    }

    @Override
    public float kodek$steer() {
        return kodek$steer;
    }

    @Override
    public void kodek$setPose(float pitch, float roll, float steer) {
        kodek$pitch = pitch;
        kodek$roll = roll;
        kodek$steer = steer;
    }
}