package org.example.service;

import org.example.infrastructure.persistence.memory.InMemoryAddressRepository;
import org.example.infrastructure.persistence.memory.InMemoryUserRepository;
import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Address;
import org.example.model.vo.ContactInfo;
import org.example.repository.AddressRepository;
import org.example.repository.UserRepository;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class UserService {

    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final Map<String, String> resetTokens = new HashMap<>();

    private User currentUser;

    public UserService() {
        this(new InMemoryUserRepository(),
                new InMemoryAddressRepository());
    }

    public UserService(
            UserRepository userRepository,
            AddressRepository addressRepository
    ) {
        if (userRepository == null || addressRepository == null) {
            throw new IllegalArgumentException(
                    "Repositories cannot be null.");
        }

        this.userRepository = userRepository;
        this.addressRepository = addressRepository;
    }

    public User register(
            String fullName,
            String email,
            String phone,
            String password
    ) {
        return registerWithRole(
                fullName, email, phone, password, UserRole.CUSTOMER);
    }

    public User registerWithRole(
            String fullName,
            String email,
            String phone,
            String password,
            UserRole role
    ) {
        ContactInfo contact = new ContactInfo(email, phone);

        if (contact.getEmail() != null
                && userRepository.existsByEmail(contact.getEmail())) {
            throw new DomainException("Email already exists.");
        }

        if (contact.getPhoneNumber() != null
                && userRepository.existsByPhoneNumber(
                        contact.getPhoneNumber())) {
            throw new DomainException("Phone number already exists.");
        }

        User user = new User(
                UUID.randomUUID().toString(),
                fullName,
                contact,
                hashPassword(password),
                role
        );

        userRepository.save(user);
        return user;
    }

    public User login(String identifier, String password) {
        if (identifier == null || identifier.isBlank()) {
            throw new ValidationException(
                    "Email or phone number cannot be empty.");
        }

        if (password == null || password.isBlank()) {
            throw new ValidationException("Password cannot be empty.");
        }

        String normalized = identifier.trim();

        Optional<User> result = normalized.contains("@")
                ? userRepository.findByEmail(
                        normalized.toLowerCase(Locale.ROOT))
                : userRepository.findByPhoneNumber(normalized);

        User user = result.orElseThrow(
                () -> new DomainException(
                        "Invalid email/phone or password."));

        if (!user.isActive()
                || !verifyPassword(password, user.getPasswordHash())) {
            throw new DomainException(
                    "Invalid email/phone or password.");
        }

        loadAddresses(user);
        currentUser = user;
        return user;
    }

    public void logout() {
        if (currentUser == null) {
            throw new DomainException("No user logged in.");
        }
        currentUser = null;
    }

    public User getCurrentUser() {
        if (currentUser == null) {
            throw new DomainException("Please log in.");
        }
        return currentUser;
    }

    public User requireAdmin() {
        User user = getCurrentUser();

        if (user.getRole() != UserRole.ADMIN) {
            throw new DomainException(
                    "Access denied. Admin privileges required.");
        }
        return user;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public User findById(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(
                        () -> new DomainException("User not found."));

        loadAddresses(user);
        return user;
    }

    public User findByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ValidationException("Email cannot be empty.");
        }

        User user = userRepository.findByEmail(
                email.trim().toLowerCase(Locale.ROOT))
                .orElseThrow(
                        () -> new DomainException("User not found."));

        loadAddresses(user);
        return user;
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

        String token = UUID.randomUUID().toString();
        resetTokens.put(token, result.get().getId());
        return Optional.of(token);
    }

    public void resetPassword(String token, String newPassword) {
        String userId = resetTokens.remove(token);

        if (userId == null) {
            throw new DomainException("Invalid token.");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(
                        () -> new DomainException("User not found."));

        user.changePasswordHash(hashPassword(newPassword));
        userRepository.update(user);

        if (currentUser != null
                && currentUser.getId().equals(userId)) {
            currentUser = user;
        }
    }

    public void updateProfile(
            String fullName,
            String email,
            String phone
    ) {
        User user = getCurrentUser();
        ContactInfo updated = new ContactInfo(email, phone);

        if (updated.getEmail() != null) {
            Optional<User> owner =
                    userRepository.findByEmail(updated.getEmail());

            if (owner.isPresent()
                    && !owner.get().getId().equals(user.getId())) {
                throw new DomainException("Email already used.");
            }
        }

        if (updated.getPhoneNumber() != null) {
            Optional<User> owner =
                    userRepository.findByPhoneNumber(
                            updated.getPhoneNumber());

            if (owner.isPresent()
                    && !owner.get().getId().equals(user.getId())) {
                throw new DomainException("Phone number already used.");
            }
        }

        user.editProfile(fullName, updated);
        userRepository.update(user);
    }

    public void addAddress(Address address) {
        User user = getCurrentUser();

        user.addAddress(address);
        Address storedAddress = user.getAddress(address.getId());

        addressRepository.save(user.getId(), storedAddress);
    }

    public void updateAddress(Address address) {
        User user = getCurrentUser();

        user.updateAddress(address);
        Address updatedAddress = user.getAddress(address.getId());

        addressRepository.update(user.getId(), updatedAddress);
    }

    public void removeAddress(String addressId) {
        User user = getCurrentUser();
        Address removed = user.getAddress(addressId);

        String replacementId = null;

        if (removed.isDefaultAddress()) {
            replacementId = user.getAddresses().stream()
                    .filter(address ->
                            !address.getId().equals(addressId))
                    .map(Address::getId)
                    .findFirst()
                    .orElse(null);
        }

        addressRepository.delete(
                user.getId(), addressId, replacementId);

        user.removeAddress(addressId);
    }

    public void setDefaultAddress(String addressId) {
        User user = getCurrentUser();

        addressRepository.setDefault(user.getId(), addressId);
        user.setDefaultAddress(addressId);
    }

    private void loadAddresses(User user) {
        // The in-memory repository may return the same User instance.
        if (!user.getAddresses().isEmpty()) {
            return;
        }

        List<Address> addresses =
                addressRepository.findByUserId(user.getId());

        for (Address address : addresses) {
            user.addAddress(address);
        }
    }

    private String hashPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new ValidationException(
                    "Password must be at least 8 characters.");
        }

        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest(
                    password.getBytes(StandardCharsets.UTF_8));

            StringBuilder result = new StringBuilder();

            for (byte value : digest) {
                result.append(String.format("%02x", value));
            }

            return result.toString();

        } catch (Exception e) {
            throw new DomainException("Hashing failed.", e);
        }
    }

    private boolean verifyPassword(String password, String stored) {
        if (password == null || stored == null) {
            return false;
        }
        return hashPassword(password).equals(stored);
    }
}
