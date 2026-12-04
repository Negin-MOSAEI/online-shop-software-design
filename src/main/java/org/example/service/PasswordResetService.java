package org.example.service;

import org.example.model.entity.User;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.repository.UserRepository;
import org.example.security.PasswordEncoder;
import org.example.service.port.IdGenerator;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class PasswordResetService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final IdGenerator idGenerator;
    private final SessionContext sessionContext;
    private final Map<String, String> resetTokens = new HashMap<>();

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

        String normalized = identifier.trim();

        Optional<User> result = normalized.contains("@")
                ? userRepository.findByEmail(
                        normalized.toLowerCase(Locale.ROOT))
                : userRepository.findByPhoneNumber(normalized);

        if (result.isEmpty()) {
            return Optional.empty();
        }

        String token = idGenerator.generate();
        resetTokens.put(token, result.get().getId());
        return Optional.of(token);
    }

    public void resetPassword(String token, String newPassword) {
        String userId = resetTokens.remove(token);

        if (userId == null) {
            throw new DomainException("Invalid token.");
        }

        if (newPassword == null || newPassword.length() < 8) {
            throw new ValidationException(
                    "Password must be at least 8 characters.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(
                        () -> new DomainException("User not found."));

        user.changePasswordHash(passwordEncoder.hash(newPassword));
        userRepository.update(user);
        sessionContext.refreshCurrentUser(user);
    }
}