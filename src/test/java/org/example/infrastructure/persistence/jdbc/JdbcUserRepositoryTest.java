package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.vo.ContactInfo;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JdbcUserRepositoryTest {

    private final JdbcUserRepository repository =
            new JdbcUserRepository();

    @Test
    void shouldSaveAndFindUserById() throws Exception {

        String userId = UUID.randomUUID().toString();

        User user = new User(
                userId,
                "Test User",
                new ContactInfo(
                        "test-" + userId + "@example.com",
                        "0912" + String.format("%07d",
                                Math.abs(userId.hashCode()) % 10000000)
                ),
                "test-password-hash",
                UserRole.CUSTOMER
        );

        try {
            repository.save(user);

            User savedUser = repository.findById(userId)
                    .orElseThrow();

            assertEquals(user.getId(), savedUser.getId());
            assertEquals(user.getFullName(), savedUser.getFullName());
            assertEquals(
                    user.getContactInfo().getEmail(),
                    savedUser.getContactInfo().getEmail()
            );
            assertEquals(
                    user.getContactInfo().getPhoneNumber(),
                    savedUser.getContactInfo().getPhoneNumber()
            );
            assertEquals(user.getRole(), savedUser.getRole());
            assertEquals(
                    user.getCreatedAt().truncatedTo(ChronoUnit.MICROS),
                    savedUser.getCreatedAt()
            );
            assertTrue(savedUser.isActive());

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
}
