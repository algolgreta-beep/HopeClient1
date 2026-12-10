
package com.polarleak;

import com.polarleak.natives.NativeBridge;
import com.polarleak.util.Gate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

final class Integrity {

    /* rewritten by Polarfuscator stage E - keep field name+desc exact */
    static String DATA = "";

    private Integrity() {}

    static void check() {
        try {
            if (DATA.isEmpty()) { bad(); return; }
            String raw = new String(Base64.getDecoder().decode(DATA), StandardCharsets.UTF_8);
            for (String entry : raw.split(",")) {
                int p = entry.indexOf('|');
                if (p <= 0) { bad(); return; }
                String cn = entry.substring(0, p);
                String want = entry.substring(p + 1);
                InputStream is = Integrity.class.getResourceAsStream('/' + cn + ".class");
                if (is == null) { bad(); return; }
                byte[] bytes;
                try (is) {
                    bytes = is.readAllBytes();
                }
                if (!NativeBridge.isLoaded() || !NativeBridge.verifyDigest(bytes, want)) { bad(); return; }
            }
        } catch (Throwable t) {
            bad();
        }
    }

    private static void bad() {
        Gate.clean = false;
    }
}
