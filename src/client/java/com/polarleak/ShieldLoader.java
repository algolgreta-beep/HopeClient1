
package com.polarleak;

import com.polarleak.natives.NativeBridge;
import com.polarleak.util.Gate;

import java.io.InputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HashMap;
import java.util.Map;

final class ShieldLoader extends ClassLoader {

    static {
        registerAsParallelCapable();
    }

    private static final String RESOURCE = "assets/polarleak/shield/polar.bin";
    private static final int    MAGIC    = 0x524C4F50;

    private static volatile ShieldLoader self;

    private final Map<String, byte[]> cipher = new HashMap<>();
    private final Map<String, byte[]> tag    = new HashMap<>();

    private ShieldLoader() {
        super(ShieldLoader.class.getClassLoader());
    }

    /* package-visible surface - only PolarLeakClient (plain) ever calls these two */

    static synchronized void install() throws Exception {
        if (self != null) return;
        ShieldLoader l = new ShieldLoader();
        l.readPayload();
        self = l;
    }

    static Class<?> force(String name) throws Throwable {
        ShieldLoader l = self;
        if (l == null) return null;
        return Class.forName(name, true, l);
    }

    /* payload: format POLR | u32 count | { u16 name_len | utf8 name | 32B tag | u32 len | CT } per entry
   tag = HMAC-SHA256(mac_key, name || 0x00 || CT) - encrypt-then-MAC, key never leaves native */

    private void readPayload() throws Exception {
        InputStream is = ShieldLoader.class.getResourceAsStream('/' + RESOURCE);
        if (is == null) throw new IllegalStateException("seal bin missing");
        byte[] raw = is.readAllBytes();

        ByteBuffer buf = ByteBuffer.wrap(raw).order(ByteOrder.LITTLE_ENDIAN);
        if (buf.getInt() != MAGIC) throw new IllegalStateException("seal magic mismatch");

        int count = buf.getInt();
        if (count <= 0 || count > 65535) throw new IllegalStateException("seal count");
        for (int i = 0; i < count; i++) {
            int nl = buf.getShort() & 0xFFFF;
            if (nl <= 0 || nl > buf.remaining()) throw new IllegalStateException("seal name");
            byte[] nb = new byte[nl];
            buf.get(nb);
            String name = new String(nb, StandardCharsets.UTF_8);

            if (buf.remaining() < 32) throw new IllegalStateException("seal tag");
            byte[] tg = new byte[32];
            buf.get(tg);

            if (buf.remaining() < 4) throw new IllegalStateException("seal len");
            int plen = buf.getInt();
            if (plen <= 0 || plen > buf.remaining()) throw new IllegalStateException("seal body");
            byte[] ct = new byte[plen];
            buf.get(ct);

            cipher.put(name, ct);
            tag.put(name, tg);
        }
    }

    @Override
    protected Class<?> findClass(String name) throws ClassNotFoundException {
        byte[] ct  = cipher.get(name);
        byte[] exp = tag.get(name);
        if (ct == null || exp == null) throw new ClassNotFoundException(name);

        try {
            byte[] plain = NativeBridge.isLoaded() ? NativeBridge.unseal(ct, exp, name) : null;
            if (plain == null) throw new GeneralSecurityException("seal unseal");
            String pkg = name.lastIndexOf('.') < 0 ? "" : name.substring(0, name.lastIndexOf('.'));
            if (getDefinedPackage(pkg) == null) {
                try {
                    definePackage(pkg, null, null, null, null, null, null, null);
                } catch (IllegalArgumentException raced) {
                }
            }
            Class<?> c = defineClass(name, plain, 0, plain.length);
            resolveClass(c);
            return c;
        } catch (GeneralSecurityException | RuntimeException | LinkageError e) {
            Gate.clean = false;
            throw new ClassNotFoundException(name);
        }
    }
}
