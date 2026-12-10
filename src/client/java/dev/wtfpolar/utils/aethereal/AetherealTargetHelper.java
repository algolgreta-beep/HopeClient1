package dev.wtfpolar.utils.aethereal;

import baritone.api.IBaritone;
import baritone.api.behavior.ILookBehavior;
import baritone.api.utils.Rotation;
import baritone.behavior.LookBehavior;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;

public final class AetherealTargetHelper {
    private static MethodHandle targetGetter;
    private static MethodHandle rotationGetter;
    private static MethodHandle packetRotationSetter;

    static {
        try {
            MethodHandles.Lookup lookup = MethodHandles.lookup();
            for (Field f : LookBehavior.class.getDeclaredFields()) {
                if (f.getType().getName().contains("Target")) {
                    f.setAccessible(true);
                    targetGetter = lookup.unreflectGetter(f);
                    for (Field tf : f.getType().getDeclaredFields()) {
                        if (tf.getType() == Rotation.class) {
                            tf.setAccessible(true);
                            rotationGetter = lookup.unreflectGetter(tf);
                            break;
                        }
                    }
                } else if (f.getType() == Rotation.class && Modifier.isPublic(f.getModifiers())) {
                    f.setAccessible(true);
                    packetRotationSetter = lookup.unreflectSetter(f);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private AetherealTargetHelper() {
    }

    public static Rotation getTargetRotation(IBaritone baritone) {
        if (baritone == null || targetGetter == null || rotationGetter == null) {
            return null;
        }
        try {
            ILookBehavior lookBehavior = baritone.getLookBehavior();
            if (lookBehavior instanceof LookBehavior lb) {
                Object target = targetGetter.invoke(lb);
                if (target != null) {
                    return (Rotation) rotationGetter.invoke(target);
                }
            }
        } catch (Throwable ignored) {
        }
        return null;
    }

    public static void setPacketRotation(IBaritone baritone, Rotation rot) {
        if (baritone == null || packetRotationSetter == null || rot == null) {
            return;
        }
        try {
            ILookBehavior lookBehavior = baritone.getLookBehavior();
            if (lookBehavior instanceof LookBehavior lb) {
                packetRotationSetter.invoke(lb, rot);
            }
        } catch (Throwable ignored) {
        }
    }
}
