package com.provider.webhook_delivery.security;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

public final class ApiKeyHasher {                                  // final: nobody can extend it

    private ApiKeyHasher() {                                       // private constructor: it's a pure utility, never instantiated
    }

    public static String sha256Hex(String rawKey) {                // static: call it as ApiKeyHasher.sha256Hex(...)
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");          // Java's built-in SHA-256 implementation
            byte[] hash = digest.digest(rawKey.getBytes(StandardCharsets.UTF_8)); // text -> bytes -> 32-byte hash
            return HexFormat.of().formatHex(hash);                 // 32 bytes -> 64 lowercase hex characters
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is required on every JVM", e);
        }
    }
}