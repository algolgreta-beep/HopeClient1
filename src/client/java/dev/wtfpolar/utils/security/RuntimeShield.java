package dev.wtfpolar.utils.security;

public final class RuntimeShield {

    private static volatile boolean running = false;
    private static long expectedIntegrity = 0;

    private RuntimeShield() {}

    public static void start() {
        if (running) return;
        running = true;

        if (!NativeGuard.isLoaded()) return;

        expectedIntegrity = NativeGuard.integrity();

        Thread t = new Thread(RuntimeShield::loop, "AppleShield");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        t.start();
    }

    private static void loop() {
        int tick = 0;
        while (running) {
            try {
                Thread.sleep(4000 + (long) (Math.random() * 4000));
            } catch (InterruptedException e) {
                return;
            }

            if (NativeGuard.antiDebug()) {
                panic("anti-debug heuristic");
                return;
            }

            if (++tick % 5 == 0) {
                long cur = NativeGuard.integrity();
                if (expectedIntegrity != 0 && cur != 0 && cur != expectedIntegrity) {
                    panic("integrity baseline changed");
                    return;
                }
            }

            if (tick % 25 == 0) {
                dev.wtfpolar.cosmetic.AccountLink.hwidCheck();
            }

            if (NativeGuard.isVM()) {

                System.setProperty("apple.vm", "1");
            }
        }
    }

    private static void panic(String reason) {
        running = false;
        try {
            System.clearProperty("apple.vm");
        } catch (Throwable ignored) {}

        System.err.println("[AppleShield] Secondary watchdog stopped: " + reason + "; Minecraft left running.");
    }

    public static void stop() {
        running = false;
    }
}
