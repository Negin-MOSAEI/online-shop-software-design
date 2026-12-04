package org.example.service;

import org.example.model.entity.User;

import java.util.Collection;
import java.util.Map;
import org.example.model.enums.UserRole;
import org.example.model.vo.Address;
import org.example.repository.AddressRepository;
import org.example.repository.UserRepository;
import org.example.security.PasswordEncoder;
import org.example.service.port.IdGenerator;

import java.util.Optional;

/**
 * Compatibility facade.
 * Business logic is delegated to focused services.
 */
public class UserService {

    private final SessionContext sessionContext;
    private final AuthService authService;
    private final PasswordResetService passwordResetService;
    private final ProfileService profileService;
    private final AddressService addressService;

    public UserService(
            UserRepository userRepository,
            AddressRepository addressRepository,
            PasswordEncoder passwordEncoder,
            IdGenerator idGenerator
    ) {
        this.sessionContext = new SessionContext(new AuthorizationPolicy());

        this.authService = new AuthService(
                userRepository,
                addressRepository,
                passwordEncoder,
                idGenerator,
                sessionContext
        );

        this.passwordResetService = new PasswordResetService(
                userRepository,
                passwordEncoder,
                idGenerator,
                sessionContext
        );

        this.profileService = new ProfileService(
                userRepository,
                addressRepository,
                sessionContext
        );

        this.addressService = new AddressService(
                addressRepository,
                sessionContext
        );
    }

    public User register(
            String fullName, String email, String phone, String password
    ) {
        return authService.register(fullName, email, phone, password);
    }

    public User registerWithRole(
            String fullName, String email, String phone,
            String password, UserRole role
    ) {
        return authService.registerWithRole(
                fullName, email, phone, password, role);
    }

    public User login(String identifier, String password) {
        return authService.login(identifier, password);
    }

    public void logout() {
        authService.logout();
    }

    public User getCurrentUser() {
        return sessionContext.getCurrentUser();
    }

    public User requireAdmin() {
        return sessionContext.requireAdmin();
    }

    public boolean isLoggedIn() {
        return sessionContext.isLoggedIn();
    }

    public User findById(String userId) {
        return profileService.findById(userId);
    }

    public Map<String, User> findByIds(Collection<String> userIds) {
        return profileService.findByIds(userIds);
    }

    public User findByEmail(String email) {
        return profileService.findByEmail(email);
    }

    public Optional<String> requestPasswordReset(String identifier) {
        return passwordResetService.requestPasswordReset(identifier);
    }

    public void resetPassword(String token, String newPassword) {
        passwordResetService.resetPassword(token, newPassword);
    }

    public void updateProfile(String fullName, String email, String phone) {
        profileService.updateProfile(fullName, email, phone);
    }

    public void addAddress(Address address) {
        addressService.addAddress(address);
    }

    public void updateAddress(Address address) {
        addressService.updateAddress(address);
    }

    public void removeAddress(String addressId) {
        addressService.removeAddress(addressId);
    }

    public void setDefaultAddress(String addressId) {
        addressService.setDefaultAddress(addressId);
    }
}