package org.example.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

import static org.junit.jupiter.api.Assertions.*;

class PasswordHasherTest {

    private final PasswordHasher passwordHasher = new PasswordHasher();

    @Test
    void shouldGenerateDifferentHashesForSamePassword() {
        String firstHash = passwordHasher.hash("StrongPass123");
        String secondHash = passwordHasher.hash("StrongPass123");

        assertNotEquals(firstHash, secondHash);
    }

    @Test
    void shouldVerifyCorrectPasswordAndRejectWrongPassword() {
        String hash = passwordHasher.hash("StrongPass123");

        assertTrue(passwordHasher.verify("StrongPass123", hash));
        assertFalse(passwordHasher.verify("WrongPass123", hash));
    }

    @Test
    void shouldVerifyLegacySha256HashAndMarkItForUpgrade() throws Exception {
        String password = "StrongPass123";

        byte[] digest = MessageDigest.getInstance("SHA-256")
                .digest(password.getBytes(StandardCharsets.UTF_8));

        StringBuilder legacyHash = new StringBuilder();
        for (byte value : digest) {
            legacyHash.append(String.format("%02x", value));
        }

        assertTrue(passwordHasher.verify(password, legacyHash.toString()));
        assertTrue(passwordHasher.needsUpgrade(legacyHash.toString()));
        assertFalse(passwordHasher.needsUpgrade(
                passwordHasher.hash(password)));
    }
}
