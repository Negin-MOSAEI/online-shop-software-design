package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.vo.ContactInfo;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JdbcUserRepositoryTest {

    private final JdbcUserRepository repository =
            new JdbcUserRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    @Test
    void shouldSaveAndFindUser() throws Exception {

        String userId = UUID.randomUUID().toString();
        String email = "test-" + userId + "@example.com";
        String phone = "0912" + String.format(
                "%07d",
                Math.abs(userId.hashCode()) % 10000000
        );

        User user = new User(
                userId,
                "Test User",
                new ContactInfo(email, phone),
                "test-password-hash",
                UserRole.CUSTOMER
        );

        try {
            repository.save(user);

            User savedUser = repository.findById(userId)
                    .orElseThrow();

            assertEquals(user.getId(), savedUser.getId());
            assertEquals(user.getFullName(), savedUser.getFullName());
            assertEquals(email, savedUser.getContactInfo().getEmail());
            assertEquals(phone, savedUser.getContactInfo().getPhoneNumber());
            assertEquals(user.getRole(), savedUser.getRole());

           long differenceInMicros = Math.abs(
    ChronoUnit.MICROS.between(
        user.getCreatedAt(),
        savedUser.getCreatedAt()
    )
);

assertTrue(differenceInMicros <= 1);
            assertTrue(savedUser.isActive());

            assertTrue(repository.findByEmail(email).isPresent());
            assertTrue(repository.findByPhoneNumber(phone).isPresent());

            assertTrue(repository.existsByEmail(email));
            assertTrue(repository.existsByPhoneNumber(phone));

            assertFalse(repository.findByEmail(
                    "missing@example.com").isPresent());

            assertFalse(repository.existsByEmail(
                    "missing@example.com"));

        } finally {
            try (Connection connection =
                         DatabaseConnection.getConnection();
                 PreparedStatement statement =
                         connection.prepareStatement(
                                 "DELETE FROM users WHERE id = ?")) {

                statement.setString(1, userId);
                statement.executeUpdate();
            }
        }
    }
    @Test
void shouldUpdateAndDeleteUser() throws Exception {

    String userId = UUID.randomUUID().toString();
    String email = "update-" + userId + "@example.com";
    String phone = "0912" + String.format(
            "%07d",
            Math.abs(userId.hashCode()) % 10000000
    );

    User user = new User(
            userId,
            "Original Name",
            new ContactInfo(email, phone),
            "test-password-hash",
            UserRole.CUSTOMER
    );

    try {
        repository.save(user);

        user.editProfile(
                "Updated Name",
                new ContactInfo("updated-" + userId + "@example.com", phone)
        );

        repository.update(user);

        User updatedUser = repository.findById(userId).orElseThrow();

        assertEquals("Updated Name", updatedUser.getFullName());
        assertEquals(
                "updated-" + userId + "@example.com",
                updatedUser.getContactInfo().getEmail()
        );

        repository.deleteById(userId);

        assertTrue(repository.findById(userId).isEmpty());

    } finally {
        repository.deleteById(userId);
    }
}

    @Test
    void shouldFindUsersByMultipleIds() throws Exception {
        String firstId = UUID.randomUUID().toString();
        String secondId = UUID.randomUUID().toString();

        User first = new User(
                firstId,
                "First Batch User",
                new ContactInfo("batch-first-" + firstId + "@example.com", null),
                "test-password-hash",
                UserRole.CUSTOMER
        );

        User second = new User(
                secondId,
                "Second Batch User",
                new ContactInfo("batch-second-" + secondId + "@example.com", null),
                "test-password-hash",
                UserRole.CUSTOMER
        );

        try {
            repository.save(first);
            repository.save(second);

            List<User> found = repository.findByIds(
                    List.of(firstId, secondId, "missing-user-id")
            );

            assertEquals(2, found.size());
            assertTrue(found.stream().anyMatch(user -> user.getId().equals(firstId)));
            assertTrue(found.stream().anyMatch(user -> user.getId().equals(secondId)));
            assertTrue(repository.findByIds(List.of()).isEmpty());
        } finally {
            repository.deleteById(firstId);
            repository.deleteById(secondId);
        }
    }
}
