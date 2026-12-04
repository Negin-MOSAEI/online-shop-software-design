package org.example.security;

public interface PasswordEncoder {

    String hash(String password);

    boolean verify(String password, String storedHash);

    boolean needsUpgrade(String storedHash);
}
