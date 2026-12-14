package com.examworkspace.db;

import com.sun.jna.Platform;
import com.sun.jna.platform.win32.Crypt32Util;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

/**
 * Protects local secrets (such as database credentials and offline evidence)
 * using Windows Data Protection API (DPAPI) tied to the current Windows user.
 */
public final class LocalSecretProtector {

    private static final String DPAPI_PREFIX = "DPAPI:";

    private LocalSecretProtector() {
    }

    public static String protect(String plaintext) {
        if (plaintext == null || plaintext.isEmpty()) {
            return "";
        }
        if (Platform.isWindows()) {
            try {
                byte[] encrypted = Crypt32Util.cryptProtectData(plaintext.getBytes(StandardCharsets.UTF_8));
                return DPAPI_PREFIX + Base64.getEncoder().encodeToString(encrypted);
            } catch (Throwable ignored) {
            }
        }
        return plaintext;
    }

    public static String unprotect(String stored) {
        if (stored == null || stored.isEmpty()) {
            return "";
        }
        if (stored.startsWith(DPAPI_PREFIX) && Platform.isWindows()) {
            try {
                byte[] encrypted = Base64.getDecoder().decode(stored.substring(DPAPI_PREFIX.length()));
                byte[] decrypted = Crypt32Util.cryptUnprotectData(encrypted);
                return new String(decrypted, StandardCharsets.UTF_8);
            } catch (Throwable ex) {
                throw new IllegalStateException("Could not decrypt DPAPI-protected local secret.", ex);
            }
        }
        return stored;
    }

    public static boolean isProtected(String stored) {
        return stored != null && stored.startsWith(DPAPI_PREFIX);
    }
}
