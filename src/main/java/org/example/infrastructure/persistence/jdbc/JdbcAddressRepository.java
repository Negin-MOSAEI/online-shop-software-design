
package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.vo.Address;
import org.example.repository.AddressRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class JdbcAddressRepository implements AddressRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcAddressRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public List<Address> findByUserId(String userId) {
        String sql = """
                SELECT id, title, recipient_name, province, city,
                       street, postal_code, phone_number, is_default
                FROM user_addresses
                WHERE user_id = ?
                ORDER BY is_default DESC, id
                """;

        List<Address> addresses = new ArrayList<>();

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, userId);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    addresses.add(mapAddress(result));
                }
            }

            return addresses;

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve user addresses.", e
            );
        }
    }

    @Override
    public void save(String userId, Address address) {
        String sql = """
                INSERT INTO user_addresses (
                    id, user_id, title, recipient_name, province,
                    city, street, postal_code, phone_number, is_default
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                boolean makeDefault = address.isDefaultAddress()
                        || !hasAddresses(connection, userId);

                if (makeDefault) {
                    clearDefaultAddress(connection, userId);
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(sql)) {

                    statement.setString(1, address.getId());
                    statement.setString(2, userId);
                    statement.setString(3, address.getTitle());
                    statement.setString(4, address.getRecipientName());
                    statement.setString(5, address.getProvince());
                    statement.setString(6, address.getCity());
                    statement.setString(7, address.getStreet());
                    statement.setString(8, address.getPostalCode());
                    statement.setString(9, address.getPhoneNumber());
                    statement.setBoolean(10, makeDefault);

                    statement.executeUpdate();
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }

        } catch (SQLException e) {
            throw new IllegalStateException("Could not save address.", e);
        }
    }

    @Override
    public void update(String userId, Address address) {
        String sql = """
                UPDATE user_addresses
                SET title = ?,
                    recipient_name = ?,
                    province = ?,
                    city = ?,
                    street = ?,
                    postal_code = ?,
                    phone_number = ?,
                    is_default = ?
                WHERE id = ? AND user_id = ?
                """;

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                if (address.isDefaultAddress()) {
                    clearDefaultAddress(connection, userId);
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(sql)) {

                    statement.setString(1, address.getTitle());
                    statement.setString(2, address.getRecipientName());
                    statement.setString(3, address.getProvince());
                    statement.setString(4, address.getCity());
                    statement.setString(5, address.getStreet());
                    statement.setString(6, address.getPostalCode());
                    statement.setString(7, address.getPhoneNumber());
                    statement.setBoolean(8, address.isDefaultAddress());
                    statement.setString(9, address.getId());
                    statement.setString(10, userId);

                    int affectedRows = statement.executeUpdate();

                    if (affectedRows == 0) {
                        throw new IllegalStateException(
                                "Address not found for this user."
                        );
                    }
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }

        } catch (SQLException e) {
            throw new IllegalStateException("Could not update address.", e);
        }
    }

    @Override
    public void delete(
            String userId,
            String addressId,
            String newDefaultAddressId
    ) {
        String deleteSql = """
                DELETE FROM user_addresses
                WHERE id = ? AND user_id = ?
                """;

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                if (newDefaultAddressId != null) {
                    clearDefaultAddress(connection, userId);

                    String defaultSql = """
                            UPDATE user_addresses
                            SET is_default = TRUE
                            WHERE id = ? AND user_id = ?
                            """;

                    try (PreparedStatement statement =
                                 connection.prepareStatement(defaultSql)) {

                        statement.setString(1, newDefaultAddressId);
                        statement.setString(2, userId);

                        if (statement.executeUpdate() == 0) {
                            throw new IllegalStateException(
                                    "Replacement address not found."
                            );
                        }
                    }
                }

                try (PreparedStatement statement =
                             connection.prepareStatement(deleteSql)) {

                    statement.setString(1, addressId);
                    statement.setString(2, userId);

                    if (statement.executeUpdate() == 0) {
                        throw new IllegalStateException(
                                "Address not found for this user."
                        );
                    }
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }

        } catch (SQLException e) {
            throw new IllegalStateException("Could not delete address.", e);
        }
    }

    @Override
    public void setDefault(String userId, String addressId) {
        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                clearDefaultAddress(connection, userId);

                String sql = """
                        UPDATE user_addresses
                        SET is_default = TRUE
                        WHERE id = ? AND user_id = ?
                        """;

                try (PreparedStatement statement =
                             connection.prepareStatement(sql)) {

                    statement.setString(1, addressId);
                    statement.setString(2, userId);

                    if (statement.executeUpdate() == 0) {
                        throw new IllegalStateException(
                                "Address not found for this user."
                        );
                    }
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);
                throw e;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not change default address.", e
            );
        }
    }

    private boolean hasAddresses(
            Connection connection,
            String userId
    ) throws SQLException {

        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM user_addresses
                    WHERE user_id = ?
                )
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, userId);

            try (ResultSet result = statement.executeQuery()) {
                result.next();
                return result.getBoolean(1);
            }
        }
    }

    private void clearDefaultAddress(
            Connection connection,
            String userId
    ) throws SQLException {

        String sql = """
                UPDATE user_addresses
                SET is_default = FALSE
                WHERE user_id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, userId);
            statement.executeUpdate();
        }
    }

    private Address mapAddress(ResultSet result) throws SQLException {
        return new Address(
                result.getString("id"),
                result.getString("title"),
                result.getString("recipient_name"),
                result.getString("province"),
                result.getString("city"),
                result.getString("street"),
                result.getString("postal_code"),
                result.getString("phone_number"),
                result.getBoolean("is_default")
        );
    }

    private void rollback(Connection connection, Exception originalError) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            originalError.addSuppressed(rollbackError);
        }
    }
}

