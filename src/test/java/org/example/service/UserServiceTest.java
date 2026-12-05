package org.example.service;

import org.example.model.entity.User;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class UserServiceTest {

    private UserService userService;

    @BeforeEach
    void setUp() {
        userService = new UserService(
                new org.example.infrastructure.persistence.memory.InMemoryUserRepository(),
                new org.example.infrastructure.persistence.memory.InMemoryAddressRepository(),
                new org.example.security.PasswordHasher(),
                new org.example.infrastructure.id.UuidGenerator()
        );
    }

    @Test
    void shouldRegisterWithEmailOnly() {
        User user = userService.register(
                "Test User",
                "test@example.com",
                null,
                "password123"
        );

        assertNotNull(user);
        assertEquals("test@example.com",
                user.getContactInfo().getEmail());
        assertNull(user.getContactInfo().getPhoneNumber());
    }

    @Test
    void shouldRegisterWithPhoneOnly() {
        User user = userService.register(
                "Test User",
                null,
                "09123456789",
                "password123"
        );

        assertNotNull(user);
        assertNull(user.getContactInfo().getEmail());
        assertEquals("09123456789",
                user.getContactInfo().getPhoneNumber());
    }

    @Test
    void shouldRejectRegistrationWithoutEmailAndPhone() {
        assertThrows(
                ValidationException.class,
                () -> userService.register(
                        "Test User",
                        null,
                        null,
                        "password123"
                )
        );
    }

    @Test
    void shouldRejectDuplicateEmail() {
        userService.register(
                "First User",
                "duplicate@example.com",
                "09123456789",
                "password123"
        );

        assertThrows(
                DomainException.class,
                () -> userService.register(
                        "Second User",
                        "duplicate@example.com",
                        "09123456788",
                        "password123"
                )
        );
    }

    @Test
    void shouldRejectDuplicatePhoneNumber() {
        userService.register(
                "First User",
                "first@example.com",
                "09123456789",
                "password123"
        );

        assertThrows(
                DomainException.class,
                () -> userService.register(
                        "Second User",
                        "second@example.com",
                        "09123456789",
                        "password123"
                )
        );
    }

    @Test
    void shouldLoginWithPhoneNumber() {
        userService.register(
                "Test User",
                null,
                "09123456789",
                "password123"
        );

        User loggedInUser = userService.login(
                "09123456789",
                "password123"
        );

        assertNotNull(loggedInUser);
        assertEquals("Test User", loggedInUser.getFullName());
        assertTrue(userService.isLoggedIn());
    }

    @Test
    void shouldAllowRemovingEmailWhileKeepingPhone() {
        userService.register(
                "Test User",
                "test@example.com",
                "09123456789",
                "password123"
        );

        userService.login("test@example.com", "password123");

        userService.updateProfile(
                "Updated User",
                null,
                "09123456789"
        );

        User updatedUser = userService.getCurrentUser();

        assertEquals("Updated User", updatedUser.getFullName());
        assertNull(updatedUser.getContactInfo().getEmail());
        assertEquals(
                "09123456789",
                updatedUser.getContactInfo().getPhoneNumber()
        );

        assertThrows(
                DomainException.class,
                () -> userService.login(
                        "test@example.com",
                        "password123"
                )
        );

        assertDoesNotThrow(
                () -> userService.login(
                        "09123456789",
                        "password123"
                )
        );
    }

    @Test
    void shouldRejectRemovingBothContactMethods() {
        userService.register(
                "Test User",
                "test@example.com",
                "09123456789",
                "password123"
        );

        userService.login("test@example.com", "password123");

        assertThrows(
                ValidationException.class,
                () -> userService.updateProfile(
                        "Updated User",
                        null,
                        null
                )
        );

        User user = userService.getCurrentUser();

        assertEquals(
                "test@example.com",
                user.getContactInfo().getEmail()
        );

        assertEquals(
                "09123456789",
                user.getContactInfo().getPhoneNumber()
        );
    }
}
