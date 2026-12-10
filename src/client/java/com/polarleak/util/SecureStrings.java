
package com.polarleak.util;

import com.polarleak.natives.NativeBridge;

public final class SecureStrings {

    private SecureStrings() {}

    public static String dec(String blob) {
        try {
            return NativeBridge.isLoaded() ? NativeBridge.strDec(blob) : "";
        } catch (Throwable t) {
            return "";
        }
    }
}