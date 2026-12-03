package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.vo.ContactInfo;
import org.example.repository.UserRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;

public class JdbcUserRepository implements UserRepository {

    @Override
    public void save(User user) {
        String sql = """
                INSERT INTO users (
                    id, full_name, email, phone_number,
                    password_hash, role, created_at, active
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, user.getId());
            statement.setString(2, user.getFullName());
            statement.setString(3, user.getContactInfo().getEmail());
            statement.setString(4, user.getContactInfo().getPhoneNumber());
            statement.setString(5, user.getPasswordHash());
            statement.setString(6, user.getRole().name());
            statement.setTimestamp(7, Timestamp.valueOf(user.getCreatedAt()));
            statement.setBoolean(8, user.isActive());

            statement.executeUpdate();

        } catch (SQLException e) {
            throw new IllegalStateException("Could not save user.", e);
        }
    }

    @Override
    public Optional<User> findById(String id) {
        String sql = """
                SELECT id, full_name, email, phone_number,
                       password_hash, role, created_at, active
                FROM users
                WHERE id = ?
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return Optional.of(mapUser(result));
                }
                return Optional.empty();
            }

        } catch (SQLException e) {
            throw new IllegalStateException("Could not find user.", e);
        }
    }

    private User mapUser(ResultSet result) throws SQLException {
        ContactInfo contactInfo = new ContactInfo(
                result.getString("email"),
                result.getString("phone_number")
        );

        User user = new User(
                result.getString("id"),
                result.getString("full_name"),
                contactInfo,
                result.getString("password_hash"),
                UserRole.valueOf(result.getString("role")),
                result.getTimestamp("created_at").toLocalDateTime()
        );

        if (!result.getBoolean("active")) {
            user.deactivate();
        }

        return user;
    }

    @Override
    public Optional<User> findByEmail(String email) {
        throw new UnsupportedOperationException("Not implemented yet.");
    }

    @Override
    public Optional<User> findByPhoneNumber(String phoneNumber) {
        throw new UnsupportedOperationException("Not implemented yet.");
    }

    @Override
    public boolean existsByEmail(String email) {
        throw new UnsupportedOperationException("Not implemented yet.");
    }

    @Override
    public boolean existsByPhoneNumber(String phoneNumber) {
        throw new UnsupportedOperationException("Not implemented yet.");
    }

    @Override
    public java.util.List<User> findAll() {
        throw new UnsupportedOperationException("Not implemented yet.");
    }

    @Override
    public void update(User user) {
        throw new UnsupportedOperationException("Not implemented yet.");
    }

    @Override
    public void deleteById(String id) {
        throw new UnsupportedOperationException("Not implemented yet.");
    }
}
