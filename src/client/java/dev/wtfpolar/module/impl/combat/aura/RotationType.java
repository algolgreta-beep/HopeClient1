package dev.wtfpolar.module.impl.combat.aura;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import dev.wtfpolar.module.impl.combat.aura.rotation.*;

@Getter
@RequiredArgsConstructor
public enum RotationType {

    APPLE("FuntimeTEST", new AppleRotation("apple_camera.json", true)),
    HOLYWORLD("HolyWorld", new AppleHolyWorldRotation()),
    SPOOKY_TIME("SpookyTime", new dev.wtfpolar.module.impl.combat.aura.spookytime.SpookyTimeRotation()),
    UNIVERSAL("Universal", new UniversalRotation()),
    SNAP("Snap", new SnapRotation()),
    HVH("HvH", new HvHRotation());


    private final String name;
    private final RotationAura rotation;

}
