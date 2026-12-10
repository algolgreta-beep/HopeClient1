package dev.wtfpolar.utils.enc;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.BufferedReader;
import java.nio.charset.StandardCharsets;

public final class AssetCipher {

    private static final byte[] MAGIC = { 'A', 'P', 'L', 'C' };
    private static final int[] KEY = {
            0x4A, 0x9F, 0x13, 0xC7, 0x58, 0xE2, 0xB6, 0x01,
            0x7D, 0x3A, 0xF4, 0x66, 0xAC, 0x21, 0x99, 0x5B,
            0x08, 0xD5, 0x6E, 0xE9, 0x42, 0x17, 0x8B, 0xFD,
            0x30, 0xC2, 0x7A, 0x54, 0x9E, 0xE0, 0x1B, 0xB8
    };

    private AssetCipher() {}

    public static boolean isEncrypted(byte[] head) {
        if (head == null || head.length < MAGIC.length) return false;
        for (int i = 0; i < MAGIC.length; i++) {
            if (head[i] != MAGIC[i]) return false;
        }
        return true;
    }

    private static byte[] readAll(InputStream in) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) != -1) out.write(buf, 0, n);
        return out.toByteArray();
    }

    private static byte[] decrypt(byte[] data) {
        byte[] out = new byte[data.length - MAGIC.length];
        for (int i = 0; i < out.length; i++) {
            int k = KEY[(i & 31)] ^ ((i >>> 5) & 0xFF);
            out[i] = (byte) (data[i + MAGIC.length] ^ k ^ ((i * 7) & 0xFF));
        }
        return out;
    }

    public static InputStream unwrap(InputStream in) throws IOException {
        if (in == null) return null;
        byte[] all = readAll(in);
        in.close();
        if (!isEncrypted(all)) {
            return new ByteArrayInputStream(all);
        }
        return new ByteArrayInputStream(decrypt(all));
    }

    public static BufferedReader unwrapReader(InputStream in) throws IOException {
        return new BufferedReader(new InputStreamReader(unwrap(in), StandardCharsets.UTF_8));
    }
}
