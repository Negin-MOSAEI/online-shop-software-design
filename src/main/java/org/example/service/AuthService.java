package org.example.service;

import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;
import org.example.model.exception.ConflictException;
import org.example.model.exception.UnauthorizedException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Address;
import org.example.model.vo.ContactInfo;
import org.example.repository.AddressRepository;
import org.example.repository.UserRepository;
import org.example.security.PasswordEncoder;
import org.example.service.port.IdGenerator;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

public class AuthService {

    private final UserRepository userRepository;
    private final AddressRepository addressRepository;
    private final PasswordEncoder passwordEncoder;
    private final IdGenerator idGenerator;
    private final SessionContext sessionContext;

    public AuthService(
            UserRepository userRepository,
            AddressRepository addressRepository,
            PasswordEncoder passwordEncoder,
            IdGenerator idGenerator,
            SessionContext sessionContext
    ) {
        if (userRepository == null || addressRepository == null
                || passwordEncoder == null || idGenerator == null
                || sessionContext == null) {
            throw new IllegalArgumentException(
                    "AuthService dependencies cannot be null.");
        }

        this.userRepository = userRepository;
        this.addressRepository = addressRepository;
        this.passwordEncoder = passwordEncoder;
        this.idGenerator = idGenerator;
        this.sessionContext = sessionContext;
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
            throw new ConflictException("Email already exists.");
        }

        if (contact.getPhoneNumber() != null
                && userRepository.existsByPhoneNumber(
                        contact.getPhoneNumber())) {
            throw new ConflictException("Phone number already exists.");
        }

        User user = new User(
                idGenerator.generate(),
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
                || !passwordEncoder.verify(
                        password, user.getPasswordHash())) {
            throw new UnauthorizedException(
                    "Invalid email/phone or password.");
        }

        if (passwordEncoder.needsUpgrade(user.getPasswordHash())) {
            user.changePasswordHash(hashPassword(password));
            userRepository.update(user);
        }

        loadAddresses(user);
        sessionContext.startSession(user);
        return user;
    }

    public void logout() {
        sessionContext.endSession();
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

    private String hashPassword(String password) {
        if (password == null || password.length() < 8) {
            throw new ValidationException(
                    "Password must be at least 8 characters.");
        }
        return passwordEncoder.hash(password);
    }
}