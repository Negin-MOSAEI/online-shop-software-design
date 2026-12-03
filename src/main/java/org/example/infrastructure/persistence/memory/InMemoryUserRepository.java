package org.example.infrastructure.persistence.memory;

import org.example.model.entity.User;
import org.example.repository.UserRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class InMemoryUserRepository implements UserRepository {

    private final Map<String, User> users = new LinkedHashMap<>();

    @Override
    public void save(User user) {
        users.put(user.getId(), user);
    }

    @Override
    public Optional<User> findById(String id) {
        return Optional.ofNullable(users.get(id));
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }

        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);

        return users.values().stream()
                .filter(user -> normalizedEmail.equals(
                        user.getContactInfo().getEmail()))
                .findFirst();
    }

    @Override
    public Optional<User> findByPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isBlank()) {
            return Optional.empty();
        }

        String normalizedPhone = phoneNumber.trim();

        return users.values().stream()
                .filter(user -> normalizedPhone.equals(
                        user.getContactInfo().getPhoneNumber()))
                .findFirst();
    }

    @Override
    public boolean existsByEmail(String email) {
        return findByEmail(email).isPresent();
    }

    @Override
    public boolean existsByPhoneNumber(String phoneNumber) {
        return findByPhoneNumber(phoneNumber).isPresent();
    }

    @Override
    public List<User> findAll() {
        return new ArrayList<>(users.values());
    }

    @Override
    public void update(User user) {
        if (!users.containsKey(user.getId())) {
            throw new IllegalStateException("User not found for update.");
        }

        users.put(user.getId(), user);
    }

    @Override
    public void deleteById(String id) {
        users.remove(id);
    }
}
