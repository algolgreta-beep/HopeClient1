package dev.wtfpolar.module.impl.movement.kodek;

public interface KodekRiderState {
    boolean kodek$isRider();
    void kodek$setRider(boolean value);

    boolean kodek$self();
    void kodek$setSelf(boolean value);

    float kodek$pitch();
    float kodek$roll();
    float kodek$steer();
    void kodek$setPose(float pitch, float roll, float steer);
}