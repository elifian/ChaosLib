package dev.elifian.chaoslib.core.util;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

public final class ChaosDigests {
    private ChaosDigests() {
    }

    public static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required by every JRE", exception);
        }
    }
}
