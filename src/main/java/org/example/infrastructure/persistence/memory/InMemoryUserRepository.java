package org.example.infrastructure.persistence.memory;

import org.example.model.entity.User;
import org.example.repository.UserRepository;

import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Set;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

public class InMemoryUserRepository implements UserRepository {

    private final Map<String, User> users = new LinkedHashMap<>();

    @Override
    public void save(User user) {
        User stored = copy(user);

        if (users.putIfAbsent(stored.getId(), stored) != null) {
            throw new IllegalStateException("User already exists.");
        }
    }

    @Override
    public Optional<User> findById(String id) {
        return Optional.ofNullable(users.get(id))
                .map(InMemoryUserRepository::copy);
    }

    @Override
    public List<User> findByIds(Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }

        Set<String> requestedIds = new HashSet<>(ids);

        return users.values().stream()
                .filter(user -> requestedIds.contains(user.getId()))
                .map(InMemoryUserRepository::copy)
                .toList();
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
                .findFirst()
                .map(InMemoryUserRepository::copy);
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
                .findFirst()
                .map(InMemoryUserRepository::copy);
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
        return users.values().stream()
                .map(InMemoryUserRepository::copy)
                .toList();
    }

    @Override
    public void update(User user) {
        if (!users.containsKey(user.getId())) {
            throw new IllegalStateException("User not found for update.");
        }

        users.put(user.getId(), copy(user));
    }

    @Override
    public void deleteById(String id) {
        users.remove(id);
    }

    private static User copy(User source) {
        User result = new User(
                source.getId(),
                source.getFullName(),
                source.getContactInfo(),
                source.getPasswordHash(),
                source.getRole(),
                source.getCreatedAt()
        );

        for (var address : source.getAddresses()) {
            result.addAddress(address);
        }

        if (!source.isActive()) {
            result.deactivate();
        }

        return result;
    }
}
