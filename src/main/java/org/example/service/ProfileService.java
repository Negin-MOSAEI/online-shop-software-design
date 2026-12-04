package org.example.service;

import org.example.model.entity.User;
import org.example.model.exception.DomainException;
import org.example.model.exception.ConflictException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Address;
import org.example.model.vo.ContactInfo;
import org.example.repository.AddressRepository;
import org.example.repository.UserRepository;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;

public class ProfileService {

    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final SessionContext sessionContext;

    public ProfileService(
            UserRepository userRepository,
            AddressRepository addressRepository,
            SessionContext sessionContext
    ) {
        if (userRepository == null || addressRepository == null
                || sessionContext == null) {
            throw new IllegalArgumentException(
                    "ProfileService dependencies cannot be null.");
        }

        this.userRepository = userRepository;
        this.addressRepository = addressRepository;
        this.sessionContext = sessionContext;
    }

    public User findById(String userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(
                        () -> new DomainException("User not found."));

        loadAddresses(user);
        return user;
    }

    public Map<String, User> findByIds(Collection<String> userIds) {
        if (userIds == null || userIds.isEmpty()) {
            return Map.of();
        }

        Map<String, User> usersById = new LinkedHashMap<>();

        for (User user : userRepository.findByIds(userIds)) {
            usersById.put(user.getId(), user);
        }

        return usersById;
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

    public void updateProfile(
            String fullName,
            String email,
            String phone
    ) {
        User user = sessionContext.getCurrentUser();
        ContactInfo updated = new ContactInfo(email, phone);

        if (updated.getEmail() != null) {
            Optional<User> owner =
                    userRepository.findByEmail(updated.getEmail());

            if (owner.isPresent()
                    && !owner.get().getId().equals(user.getId())) {
                throw new ConflictException("Email already used.");
            }
        }

        if (updated.getPhoneNumber() != null) {
            Optional<User> owner =
                    userRepository.findByPhoneNumber(
                            updated.getPhoneNumber());

            if (owner.isPresent()
                    && !owner.get().getId().equals(user.getId())) {
                throw new ConflictException("Phone number already used.");
            }
        }

        user.editProfile(fullName, updated);
        userRepository.update(user);
    }

    private void loadAddresses(User user) {
        if (!user.getAddresses().isEmpty()) {
            return;
        }

        List<Address> addresses =
                addressRepository.findByUserId(user.getId());

        for (Address address : addresses) {
            user.addAddress(address);
        }
    }
}