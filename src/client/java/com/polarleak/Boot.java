package com.polarleak;

import com.polarleak.natives.NativeBridge;
import com.polarleak.util.Ban;
import com.polarleak.util.Gate;

public final class Boot {
    private static volatile boolean alive = false;

    public static void install() {
        if (!alive) {
            synchronized (Boot.class) {
                if (!alive) {
                    alive = true;
                    if (Ban.active()) {
                        Gate.clean = false;
                        Gate.flags |= 1;
                        return;
                    }
                    try {
                        if (!NativeBridge.isLoaded()) NativeBridge.load();
                    } catch (Throwable ignored) {
                    }
                    try {
                        ShieldLoader.install();
                    } catch (Throwable ignored) {
                    }
                    int env = NativeBridge.isLoaded() ? NativeBridge.verifyEnv() : 0;
                    if (agentAttached()) env |= 1;
                    Gate.degradeIfDirty(env);
                    try {
                        if (Gate.allow()) Integrity.check(); else Gate.clean = false;
                    } catch (Throwable ignored) {
                    }
                }
            }
        }
    }

    private static boolean agentAttached() {
        try {
            for (String a : java.lang.management.ManagementFactory.getRuntimeMXBean().getInputArguments()) {
                if (a == null) continue;
                String s = a.toLowerCase(java.util.Locale.ROOT);
                if (s.startsWith("-javaagent") || s.startsWith("-agentpath") || s.startsWith("-agentlib")
                        || s.startsWith("-xrunjdwp") || s.contains("jdwp")) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    private Boot() {}
}
