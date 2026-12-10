package dev.wtfpolar.utils.security;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public final class Crypto {

    private static final String BUILD_KEY = "AppleClient-5.0::change-me";

    private Crypto() {}

    private static byte[] deriveKey() {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(BUILD_KEY.getBytes(StandardCharsets.UTF_8));
            md.update((byte) 0xA9);
            md.update(NativeGuard.hwid().getBytes(StandardCharsets.UTF_8));
            return md.digest();
        } catch (Exception e) {
            return BUILD_KEY.getBytes(StandardCharsets.UTF_8);
        }
    }

    public static String encrypt(String plain) {
        try {
            byte[] iv = new byte[12];
            new SecureRandom().nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(deriveKey(), "AES"), new GCMParameterSpec(128, iv));
            byte[] enc = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + enc.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(enc, 0, out, iv.length, enc.length);
            return Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("encrypt failed", e);
        }
    }

    public static String decrypt(String b64) {
        try {
            byte[] in = Base64.getDecoder().decode(b64);
            byte[] iv = new byte[12];
            System.arraycopy(in, 0, iv, 0, 12);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(deriveKey(), "AES"), new GCMParameterSpec(128, iv));
            return new String(c.doFinal(in, 12, in.length - 12), StandardCharsets.UTF_8);
        } catch (Exception e) {
            return "";
        }
    }

    public static String xteaEncrypt(String plain) {
        byte[] raw = plain.getBytes(StandardCharsets.UTF_8);
        int pad = (8 - raw.length % 8) % 8;
        byte[] in = new byte[raw.length + pad];
        System.arraycopy(raw, 0, in, 0, raw.length);
        return Base64.getEncoder().encodeToString(NativeGuard.xtea(in, false));
    }

    public static String xteaDecrypt(String b64) {
        byte[] dec = NativeGuard.xtea(Base64.getDecoder().decode(b64), true);
        int end = dec.length;
        while (end > 0 && dec[end - 1] == 0) end--;
        return new String(dec, 0, end, StandardCharsets.UTF_8);
    }

    public static void main(String[] args) {
        if (args.length == 0) {
            System.out.println("Usage: Crypto <text>");
            return;
        }
        System.out.println(encrypt(String.join(" ", args)));
    }
}
