package org.example.service;

import org.example.model.entity.User;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.repository.UserRepository;
import org.example.security.PasswordEncoder;
import org.example.service.port.IdGenerator;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class PasswordResetService {

    private static final Duration TOKEN_LIFETIME = Duration.ofMinutes(15);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final IdGenerator idGenerator;
    private final SessionContext sessionContext;
    private final Map<String, ResetToken> resetTokens = new HashMap<>();

    public PasswordResetService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            IdGenerator idGenerator,
            SessionContext sessionContext
    ) {
        if (userRepository == null || passwordEncoder == null
                || idGenerator == null || sessionContext == null) {
            throw new IllegalArgumentException(
                    "PasswordResetService dependencies cannot be null.");
        }

        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.idGenerator = idGenerator;
        this.sessionContext = sessionContext;
    }

    public Optional<String> requestPasswordReset(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new ValidationException(
                    "Email or phone number cannot be empty.");
        }

        removeExpiredTokens();

        String normalized = identifier.trim();

        Optional<User> result = normalized.contains("@")
                ? userRepository.findByEmail(
                        normalized.toLowerCase(Locale.ROOT))
                : userRepository.findByPhoneNumber(normalized);

        if (result.isEmpty()) {
            return Optional.empty();
        }

        String token = idGenerator.generate();
        resetTokens.put(token, new ResetToken(
                result.get().getId(),
                Instant.now().plus(TOKEN_LIFETIME)));

        return Optional.of(token);
    }

    public void resetPassword(String token, String newPassword) {
        if (newPassword == null || newPassword.length() < 8) {
            throw new ValidationException(
                    "Password must be at least 8 characters.");
        }

        if (token == null || token.isBlank()) {
            throw new DomainException("Invalid or expired token.");
        }

        ResetToken resetToken = resetTokens.get(token);

        if (resetToken == null || !resetToken.expiresAt().isAfter(Instant.now())) {
            resetTokens.remove(token);
            throw new DomainException("Invalid or expired token.");
        }

        resetTokens.remove(token);

        User user = userRepository.findById(resetToken.userId())
                .orElseThrow(() -> new DomainException("User not found."));

        user.changePasswordHash(passwordEncoder.hash(newPassword));
        userRepository.update(user);
        sessionContext.refreshCurrentUser(user);
    }

    private void removeExpiredTokens() {
        Instant now = Instant.now();

        resetTokens.entrySet().removeIf(
                entry -> !entry.getValue().expiresAt().isAfter(now));
    }

    private record ResetToken(String userId, Instant expiresAt) {
    }
}
