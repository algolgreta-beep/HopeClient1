package dev.wtfpolar.utils.animation;

@FunctionalInterface
public interface Easing {
    double ease(double value);
}