package org.example.security;

import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

public class PasswordHasher implements PasswordEncoder {

    private static final int ITERATIONS = 600_000;
    private static final int SALT_LENGTH = 16;
    private static final int HASH_LENGTH = 32;

    private final SecureRandom secureRandom = new SecureRandom();

    public String hash(String password) {
        if (password == null) {
            throw new IllegalArgumentException("Password cannot be null.");
        }

        byte[] salt = new byte[SALT_LENGTH];
        secureRandom.nextBytes(salt);

        byte[] hash = deriveKey(password, salt, ITERATIONS);

        return "pbkdf2$" + ITERATIONS + "$"
                + Base64.getEncoder().encodeToString(salt) + "$"
                + Base64.getEncoder().encodeToString(hash);
    }

    public boolean verify(String password, String storedHash) {
        if (password == null || storedHash == null) {
            return false;
        }

        if (storedHash.startsWith("pbkdf2$")) {
            return verifyPbkdf2(password, storedHash);
        }

        // Backward compatibility with hashes created by the old system.
        return verifyLegacySha256(password, storedHash);
    }

    public boolean needsUpgrade(String storedHash) {
        return storedHash != null && !storedHash.startsWith("pbkdf2$");
    }

    private boolean verifyPbkdf2(String password, String storedHash) {
        try {
            String[] parts = storedHash.split("\\$");

            if (parts.length != 4) {
                return false;
            }

            int iterations = Integer.parseInt(parts[1]);
            if (iterations <= 0 || iterations > 2_000_000) {
                return false;
            }

            byte[] salt = Base64.getDecoder().decode(parts[2]);
            byte[] expectedHash = Base64.getDecoder().decode(parts[3]);

            if (salt.length < SALT_LENGTH
                    || expectedHash.length != HASH_LENGTH) {
                return false;
            }

            byte[] actualHash = deriveKey(password, salt, iterations);

            return MessageDigest.isEqual(expectedHash, actualHash);

        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private boolean verifyLegacySha256(
            String password,
            String storedHash
    ) {
        if (!storedHash.matches("[0-9a-fA-F]{64}")) {
            return false;
        }

        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(password.getBytes(java.nio.charset.StandardCharsets.UTF_8));

            StringBuilder result = new StringBuilder();

            for (byte value : digest) {
                result.append(String.format("%02x", value));
            }

            return MessageDigest.isEqual(
                    result.toString().getBytes(
                            java.nio.charset.StandardCharsets.UTF_8),
                    storedHash.toLowerCase().getBytes(
                            java.nio.charset.StandardCharsets.UTF_8)
            );

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Legacy password verification failed.", e);
        }
    }

    private byte[] deriveKey(
            String password,
            byte[] salt,
            int iterations
    ) {
        PBEKeySpec spec = new PBEKeySpec(
                password.toCharArray(),
                salt,
                iterations,
                HASH_LENGTH * 8
        );

        try {
            SecretKeyFactory factory =
                    SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256");

            return factory.generateSecret(spec).getEncoded();

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Password hashing failed.", e);
        } finally {
            spec.clearPassword();
        }
    }
}
