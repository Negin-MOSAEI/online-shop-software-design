
package org.example.service;

import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Address;
import org.example.model.vo.ContactInfo;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class UserService {

    private final Map<String, User> usersById = new LinkedHashMap<>();
    private final Map<String, String> userIdByEmail = new HashMap<>();
    private final Map<String, String> userIdByPhone = new HashMap<>();
    private final Map<String, String> resetTokens = new HashMap<>();

    private User currentUser;

    public User register(String fullName, String email,
                         String phone, String password) {
        return registerWithRole(
                fullName, email, phone, password, UserRole.CUSTOMER
        );
    }

    public User registerWithRole(String fullName, String email,
                                 String phone, String password,
                                 UserRole role) {

        ContactInfo contact = new ContactInfo(email, phone);

        if (contact.getEmail() != null
                && userIdByEmail.containsKey(contact.getEmail())) {
            throw new DomainException("Email already exists.");
        }

        if (contact.getPhoneNumber() != null
                && userIdByPhone.containsKey(contact.getPhoneNumber())) {
            throw new DomainException("Phone number already exists.");
        }

        User user = new User(
                UUID.randomUUID().toString(),
                fullName,
                contact,
                hashPassword(password),
                role
        );

        usersById.put(user.getId(), user);
        addContactIndexes(contact, user.getId());

        return user;
    }

    public User login(String identifier, String password) {
        if (identifier == null || identifier.isBlank()) {
            throw new ValidationException(
                    "Email or phone number cannot be empty."
            );
        }

        if (password == null || password.isBlank()) {
            throw new ValidationException("Password cannot be empty.");
        }

        String normalizedIdentifier = identifier.trim();
        String emailKey = normalizedIdentifier.toLowerCase(Locale.ROOT);

        String id = userIdByEmail.get(emailKey);

        if (id == null) {
            id = userIdByPhone.get(normalizedIdentifier);
        }

        User user = id == null ? null : usersById.get(id);

        if (user == null || !user.isActive()
                || !verifyPassword(password, user.getPasswordHash())) {
            throw new DomainException(
                    "Invalid email/phone or password."
            );
        }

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
                    "Access denied. Admin privileges required."
            );
        }

        return user;
    }

    public boolean isLoggedIn() {
        return currentUser != null;
    }

    public User findById(String userId) {
        User user = usersById.get(userId);

        if (user == null) {
            throw new DomainException("User not found.");
        }

        return user;
    }

    public User findByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new ValidationException("Email cannot be empty.");
        }

        String id = userIdByEmail.get(
                email.trim().toLowerCase(Locale.ROOT)
        );

        if (id == null) {
            throw new DomainException("User not found.");
        }

        return usersById.get(id);
    }

    public Optional<String> requestPasswordReset(String identifier) {
        if (identifier == null || identifier.isBlank()) {
            throw new ValidationException(
                    "Email or phone number cannot be empty."
            );
        }

        String normalizedIdentifier = identifier.trim();
        String emailKey = normalizedIdentifier.toLowerCase(Locale.ROOT);

        String id = userIdByEmail.get(emailKey);

        if (id == null) {
            id = userIdByPhone.get(normalizedIdentifier);
        }

        if (id == null) {
            return Optional.empty();
        }

        String token = UUID.randomUUID().toString();
        resetTokens.put(token, id);

        return Optional.of(token);
    }

    public void resetPassword(String token, String newPassword) {
        String id = resetTokens.remove(token);

        if (id == null) {
            throw new DomainException("Invalid token.");
        }

        usersById.get(id).changePasswordHash(hashPassword(newPassword));
    }

    public void updateProfile(String fullName, String email, String phone) {
        User user = getCurrentUser();

        ContactInfo updated = new ContactInfo(email, phone);

        String emailOwner = updated.getEmail() == null
                ? null
                : userIdByEmail.get(updated.getEmail());

        if (emailOwner != null && !emailOwner.equals(user.getId())) {
            throw new DomainException("Email already used.");
        }

        String phoneOwner = updated.getPhoneNumber() == null
                ? null
                : userIdByPhone.get(updated.getPhoneNumber());

        if (phoneOwner != null && !phoneOwner.equals(user.getId())) {
            throw new DomainException("Phone number already used.");
        }

        ContactInfo previous = user.getContactInfo();

        // Update the user before changing the contact indexes.
        user.editProfile(fullName, updated);

        removeContactIndexes(previous);
        addContactIndexes(updated, user.getId());
    }

    public void addAddress(Address address) {
        getCurrentUser().addAddress(address);
    }

    public void updateAddress(Address address) {
        getCurrentUser().updateAddress(address);
    }

    public void removeAddress(String addressId) {
        getCurrentUser().removeAddress(addressId);
    }

    public void setDefaultAddress(String addressId) {
        getCurrentUser().setDefaultAddress(addressId);
    }

    private void addContactIndexes(ContactInfo contact, String userId) {
        if (contact.getEmail() != null) {
            userIdByEmail.put(contact.getEmail(), userId);
        }

        if (contact.getPhoneNumber() != null) {
            userIdByPhone.put(contact.getPhoneNumber(), userId);
        }
    }

    private void removeContactIndexes(ContactInfo contact) {
        if (contact.getEmail() != null) {
            userIdByEmail.remove(contact.getEmail());
        }

        if (contact.getPhoneNumber() != null) {
            userIdByPhone.remove(contact.getPhoneNumber());
        }
    }

    private String hashPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new ValidationException(
                    "Password must be at least 8 characters."
            );
        }

        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");

            byte[] digest = md.digest(
                    password.getBytes(StandardCharsets.UTF_8)
            );

            StringBuilder sb = new StringBuilder();

            for (byte b : digest) {
                sb.append(String.format("%02x", b));
            }

            return sb.toString();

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
