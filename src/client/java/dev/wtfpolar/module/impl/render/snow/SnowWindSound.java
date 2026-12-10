package dev.wtfpolar.module.impl.render.snow;

import net.minecraft.client.sound.MovingSoundInstance;
import net.minecraft.client.sound.SoundInstance;
import net.minecraft.util.Identifier;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundCategory;
import net.minecraft.client.sound.SoundInstance.AttenuationType;

public final class SnowWindSound extends MovingSoundInstance {
    private float exposure;

    public SnowWindSound(float var1) {
        super(SoundEvent.of(Identifier.of("appleclient", "snow.wind")), SoundCategory.AMBIENT, SoundInstance.createRandom());
        this.repeat = true;
        this.repeatDelay = 0;
        this.relative = true;
        this.attenuationType = AttenuationType.NONE;
        this.pitch = 1.0F;
        this.volume = 0.001F;
        this.setExposure(var1);
    }

    public void setExposure(float var1) {
        this.exposure = Math.clamp(var1, 0.0F, 1.0F) * 0.55F;
    }

    @Override
    public boolean shouldAlwaysPlay() {
        return true;
    }

    @Override
    public void tick() {
        this.volume = this.volume + (this.exposure - this.volume) * 0.06F;
    }

    public void finish() {
        this.setDone();
    }
}
