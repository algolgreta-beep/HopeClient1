
package com.polarleak.util;

import com.polarleak.natives.NativeBridge;

public final class Gate {

    public static final int FATAL_BITS = 1 | 4 | 8;

    public static volatile boolean clean = true;
    public static volatile int     flags;

    private Gate() {}

    public static void degradeIfDirty(int envFlags) {
        flags = envFlags;
        clean = NativeBridge.isLoaded()
                ? NativeBridge.verifyPolicy(envFlags)
                : (envFlags & FATAL_BITS) == 0;
    }

    public static boolean allow() {
        if (!clean) return false;
        return !NativeBridge.isLoaded() || NativeBridge.verifyPolicy(0);
    }
}
