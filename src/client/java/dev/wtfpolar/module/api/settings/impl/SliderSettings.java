package dev.wtfpolar.module.api.settings.impl;

import java.util.function.Supplier;

public class SliderSettings extends SliderSetting {
    private final String description;

    public SliderSettings(String name, String description) {
        super(null, name, 0f, 0f, 1f, 0.01f);
        this.description = description;
    }

    public SliderSettings range(float min, float max) {
        this.min = min;
        this.max = max;
        float span = max - min;
        this.increment = span >= 8f ? 1f : span >= 1f ? 0.05f : 0.01f;
        return this;
    }

    public SliderSettings range(int min, int max) {
        return range((float) min, (float) max);
    }

    public SliderSettings setValue(float value) {
        set(value);
        return this;
    }

    public SliderSettings setValue(int value) {
        return setValue((float) value);
    }

    public SliderSettings visible(Supplier<Boolean> supplier) {
        setVisible(supplier);
        return this;
    }

    public int getInt() {
        Float current = getValue();
        return current == null ? 0 : Math.round(current);
    }

    public String getDescription() {
        return description;
    }
}