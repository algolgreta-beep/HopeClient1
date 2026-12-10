package dev.wtfpolar.module.api;

import dev.wtfpolar.utils.animation.Animation;
import dev.wtfpolar.utils.animation.satoshi.EaseInOutQuad;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum Category {
    COMBAT("Combat","v"),
    MOVEMENT("Movement","b"),
    PLAYER("Player","o"),
    OTHER("Misc","n"),
    PVE("PVE","n"),
    RENDER("Render","p");
    private final String name;
    private final String icon;

    public dev.wtfpolar.utils.animation.satoshi.Animation alphaS = new EaseInOutQuad(300,1);
    public dev.wtfpolar.utils.animation.satoshi.Animation alphaS2 = new EaseInOutQuad(300,1);

    public Animation animation = new Animation();

}