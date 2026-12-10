
package com.polarleak;

import com.polarleak.natives.NativeBridge;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class StrCrypt {

    private static final Map<String, String> CACHE = new ConcurrentHashMap<>();

    private StrCrypt() {}

    public static String d(String blob) {
        String hit = CACHE.get(blob);
        if (hit != null) return hit;
        String val = dec(blob);
        if (!val.isEmpty()) CACHE.put(blob, val);
        return val;
    }

    private static String dec(String blob) {
        try {
            return NativeBridge.isLoaded() ? NativeBridge.strDec(blob) : "";
        } catch (Throwable t) {
            return "";
        }
    }
}
