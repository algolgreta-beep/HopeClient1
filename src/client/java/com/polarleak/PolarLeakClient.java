
package com.polarleak;

import com.polarleak.natives.NativeBridge;
import com.polarleak.util.Ban;
import com.polarleak.util.Gate;
import net.fabricmc.api.ClientModInitializer;

public class PolarLeakClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        if (development()) {
            initializeModules();
            return;
        }

        try {
            NativeBridge.load();
        } catch (Throwable suppressed) {
            return;
        }

        if (Ban.active()) return;

        Boot.install();
        if (!Gate.allow()) return;

        try {
            ShieldLoader.install();
        } catch (Throwable suppressed) {
            return;
        }
        try {
            ShieldLoader.force("com.polarleak.impl.ImplRoot");
        } catch (Throwable suppressed) {
            return;
        }

        Runtime.getRuntime().addShutdownHook(new Thread(NativeBridge::shutdown));
    }

    private static boolean development() {
        try {
            if (!"true".equalsIgnoreCase(System.getProperty("fabric.development", ""))) return false;
            String cp = System.getProperty("java.class.path", "");
            return cp.contains("build\\classes") || cp.contains("build/classes")
                    || cp.contains("out\\production") || cp.contains("out/production");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static void initializeModules() {
        try {
            Class.forName("com.polarleak.impl.ImplRoot", true, PolarLeakClient.class.getClassLoader());
        } catch (Throwable ignored) {
        }
    }
}
