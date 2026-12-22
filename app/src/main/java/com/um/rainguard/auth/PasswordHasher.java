package com.um.rainguard.auth;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;

/**
 * Pure-Java PBKDF2-HMAC-SHA256 password hasher compatible with Android minSdk 24.
 * Avoids {@code java.util.Base64} and {@code PBKDF2WithHmacSHA256} SecretKeyFactory (both API 26+).
 */
public final class PasswordHasher {
    private static final String HMAC_ALGORITHM = "HmacSHA256";
    private static final int ITERATIONS = 12_000;
    private static final int SALT_BYTES = 16;
    private static final int KEY_BYTES = 32;
    private static final char[] HEX = "0123456789abcdef".toCharArray();
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {}

    public static String generateSaltHex() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return toHex(salt);
    }

    public static String hashHex(String password, String saltHex) {
        if (password == null || saltHex == null || saltHex.isEmpty()) {
            throw new IllegalArgumentException("Password and salt are required.");
        }
        byte[] salt = fromHex(saltHex);
        byte[] derived = pbkdf2HmacSha256(password.getBytes(StandardCharsets.UTF_8), salt, ITERATIONS, KEY_BYTES);
        return toHex(derived);
    }

    public static boolean verify(String password, String saltHex, String expectedHashHex) {
        if (password == null || saltHex == null || saltHex.isEmpty()
                || expectedHashHex == null || expectedHashHex.isEmpty()) {
            return false;
        }
        byte[] expected;
        try {
            expected = fromHex(expectedHashHex);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
        byte[] actual;
        try {
            byte[] salt = fromHex(saltHex);
            actual = pbkdf2HmacSha256(password.getBytes(StandardCharsets.UTF_8), salt, ITERATIONS, expected.length);
        } catch (IllegalArgumentException invalid) {
            return false;
        }
        return MessageDigest.isEqual(expected, actual);
    }

    private static byte[] pbkdf2HmacSha256(byte[] password, byte[] salt, int iterations, int keyLength) {
        try {
            Mac mac = Mac.getInstance(HMAC_ALGORITHM);
            mac.init(new SecretKeySpec(password, HMAC_ALGORITHM));
            int hashLength = mac.getMacLength();
            int blocks = (keyLength + hashLength - 1) / hashLength;
            byte[] output = new byte[blocks * hashLength];

            byte[] saltWithIndex = new byte[salt.length + 4];
            System.arraycopy(salt, 0, saltWithIndex, 0, salt.length);

            for (int block = 1; block <= blocks; block++) {
                saltWithIndex[salt.length] = (byte) (block >>> 24);
                saltWithIndex[salt.length + 1] = (byte) (block >>> 16);
                saltWithIndex[salt.length + 2] = (byte) (block >>> 8);
                saltWithIndex[salt.length + 3] = (byte) block;

                byte[] u = mac.doFinal(saltWithIndex);
                byte[] t = u.clone();
                for (int i = 1; i < iterations; i++) {
                    u = mac.doFinal(u);
                    for (int j = 0; j < t.length; j++) {
                        t[j] ^= u[j];
                    }
                }
                System.arraycopy(t, 0, output, (block - 1) * hashLength, hashLength);
            }

            if (output.length == keyLength) {
                return output;
            }
            byte[] trimmed = new byte[keyLength];
            System.arraycopy(output, 0, trimmed, 0, keyLength);
            return trimmed;
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2-HMAC-SHA256 unavailable.", e);
        }
    }

    static String toHex(byte[] bytes) {
        char[] chars = new char[bytes.length * 2];
        for (int i = 0; i < bytes.length; i++) {
            int value = bytes[i] & 0xFF;
            chars[i * 2] = HEX[value >>> 4];
            chars[i * 2 + 1] = HEX[value & 0x0F];
        }
        return new String(chars);
    }

    static byte[] fromHex(String hex) {
        int len = hex.length();
        if ((len & 1) != 0) {
            throw new IllegalArgumentException("Hex string must have even length.");
        }
        byte[] out = new byte[len / 2];
        for (int i = 0; i < len; i += 2) {
            int hi = Character.digit(hex.charAt(i), 16);
            int lo = Character.digit(hex.charAt(i + 1), 16);
            if (hi < 0 || lo < 0) {
                throw new IllegalArgumentException("Invalid hex character.");
            }
            out[i / 2] = (byte) ((hi << 4) | lo);
        }
        return out;
    }
}
