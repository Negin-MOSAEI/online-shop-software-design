package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.vo.ContactInfo;
import org.example.repository.UserRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Locale;

public class JdbcUserRepository implements UserRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcUserRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public void save(User user) {
        String sql = """
                INSERT INTO users (
                    id, full_name, email, phone_number,
                    password_hash, role, created_at, active
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = connectionProvider.getConnection();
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
            throw new PersistenceException("Could not save user.", e);
        }
    }

    @Override
    public Optional<User> findById(String id) {
        return findByField("id", id);
    }

    @Override
    public List<User> findByIds(Collection<String> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }

        List<String> normalizedIds = ids.stream()
                .filter(id -> id != null && !id.isBlank())
                .map(String::trim)
                .distinct()
                .toList();

        if (normalizedIds.isEmpty()) {
            return List.of();
        }

        String placeholders = String.join(
                ", ",
                java.util.Collections.nCopies(normalizedIds.size(), "?")
        );

        String sql = """
                SELECT id, full_name, email, phone_number,
                       password_hash, role, created_at, active
                FROM users
                WHERE id IN (%s)
                """.formatted(placeholders);

        List<User> users = new ArrayList<>();

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            for (int i = 0; i < normalizedIds.size(); i++) {
                statement.setString(i + 1, normalizedIds.get(i));
            }

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    users.add(mapUser(result));
                }
            }

            return users;

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not retrieve users by IDs.", e);
        }
    }

    @Override
    public Optional<User> findByEmail(String email) {
        if (email == null || email.isBlank()) {
            return Optional.empty();
        }
        return findByField("email", email.trim().toLowerCase(Locale.ROOT));
    }

    @Override
    public Optional<User> findByPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isBlank()) {
            return Optional.empty();
        }
        return findByField("phone_number", phoneNumber.trim());
    }

    private Optional<User> findByField(String column, String value) {
        // column is always supplied internally, never from user input.
        String sql = """
                SELECT id, full_name, email, phone_number,
                       password_hash, role, created_at, active
                FROM users
                WHERE %s = ?
                """.formatted(column);

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, value);

            try (ResultSet result = statement.executeQuery()) {
                if (result.next()) {
                    return Optional.of(mapUser(result));
                }
                return Optional.empty();
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not find user.", e);
        }
    }

    @Override
    public boolean existsByEmail(String email) {
        if (email == null || email.isBlank()) {
            return false;
        }
        return existsByField("email", email.trim().toLowerCase(Locale.ROOT));
    }

    @Override
    public boolean existsByPhoneNumber(String phoneNumber) {
        if (phoneNumber == null || phoneNumber.isBlank()) {
            return false;
        }
        return existsByField("phone_number", phoneNumber.trim());
    }

    private boolean existsByField(String column, String value) {
        // column is always supplied internally, never from user input.
        String sql = "SELECT EXISTS (SELECT 1 FROM users WHERE "
                + column + " = ?)";

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, value);

            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getBoolean(1);
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not check user existence.", e);
        }
    }

    @Override
    public List<User> findAll() {
        String sql = """
                SELECT id, full_name, email, phone_number,
                       password_hash, role, created_at, active
                FROM users
                ORDER BY created_at
                """;

        List<User> users = new ArrayList<>();

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                users.add(mapUser(result));
            }

            return users;

        } catch (SQLException e) {
            throw new PersistenceException("Could not retrieve users.", e);
        }
    }

    @Override
    public void update(User user) {
        String sql = """
                UPDATE users
                SET full_name = ?,
                    email = ?,
                    phone_number = ?,
                    password_hash = ?,
                    active = ?
                WHERE id = ?
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, user.getFullName());
            statement.setString(2, user.getContactInfo().getEmail());
            statement.setString(3, user.getContactInfo().getPhoneNumber());
            statement.setString(4, user.getPasswordHash());
            statement.setBoolean(5, user.isActive());
            statement.setString(6, user.getId());

            int affectedRows = statement.executeUpdate();

            if (affectedRows == 0) {
                throw new NotFoundException("User not found for update.");
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not update user.", e);
        }
    }

    @Override
    public void deleteById(String id) {
        String sql = "DELETE FROM users WHERE id = ?";

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);
            statement.executeUpdate();

        } catch (SQLException e) {
            throw new PersistenceException("Could not delete user.", e);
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
}
