package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Cart;
import org.example.model.exception.ValidationException;
import org.example.model.vo.CartItem;
import org.example.repository.CartRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcCartRepository implements CartRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcCartRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public Optional<Cart> findByUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new ValidationException("User ID cannot be empty.");
        }

        String findCartSql = """
                SELECT id
                FROM carts
                WHERE user_id = ?
                """;

        String findItemsSql = """
                SELECT product_id, quantity
                FROM cart_items
                WHERE cart_id = ?
                ORDER BY product_id
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement cartStatement =
                     connection.prepareStatement(findCartSql)) {

            cartStatement.setString(1, userId.trim());

            try (ResultSet cartResult = cartStatement.executeQuery()) {
                if (!cartResult.next()) {
                    return Optional.empty();
                }

                String cartId = cartResult.getString("id");
                Cart cart = new Cart(cartId, userId);

                try (PreparedStatement itemsStatement =
                             connection.prepareStatement(findItemsSql)) {

                    itemsStatement.setString(1, cartId);

                    try (ResultSet itemsResult =
                                 itemsStatement.executeQuery()) {

                        while (itemsResult.next()) {
                            cart.addItem(new CartItem(
                                    itemsResult.getString("product_id"),
                                    itemsResult.getInt("quantity")
                            ));
                        }
                    }
                }

                return Optional.of(cart);
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not retrieve cart.", e);
        }
    }

    @Override
    public void save(Cart cart) {
        if (cart == null) {
            throw new ValidationException("Cart cannot be null.");
        }

        String insertCartSql = """
                INSERT INTO carts (id, user_id)
                VALUES (?, ?)
                ON CONFLICT (user_id) DO NOTHING
                """;

        String findCartIdSql = """
                SELECT id
                FROM carts
                WHERE user_id = ?
                FOR UPDATE
                """;

        String deleteItemsSql = """
                DELETE FROM cart_items
                WHERE cart_id = ?
                """;

        String insertItemSql = """
                INSERT INTO cart_items (cart_id, product_id, quantity)
                VALUES (?, ?, ?)
                """;

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                String storedCartId;

                try (PreparedStatement insertCart =
                             connection.prepareStatement(insertCartSql)) {

                    insertCart.setString(1, cart.getId());
                    insertCart.setString(2, cart.getUserId());
                    insertCart.executeUpdate();
                }

                try (PreparedStatement findCart =
                             connection.prepareStatement(findCartIdSql)) {

                    findCart.setString(1, cart.getUserId());

                    try (ResultSet result = findCart.executeQuery()) {
                        if (!result.next()) {
                            throw new IllegalStateException(
                                    "Cart could not be created or found."
                            );
                        }

                        storedCartId = result.getString("id");
                    }
                }

                try (PreparedStatement deleteItems =
                             connection.prepareStatement(deleteItemsSql)) {

                    deleteItems.setString(1, storedCartId);
                    deleteItems.executeUpdate();
                }

                try (PreparedStatement insertItem =
                             connection.prepareStatement(insertItemSql)) {

                    for (CartItem item : cart.getItems()) {
                        insertItem.setString(1, storedCartId);
                        insertItem.setString(2, item.getProductId());
                        insertItem.setInt(3, item.getQuantity());
                        insertItem.addBatch();
                    }

                    insertItem.executeBatch();
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                if (e instanceof SQLException) {
                    throw new IllegalStateException(
                            "Could not save cart.", e);
                }

                throw (RuntimeException) e;
            }

        } catch (SQLException e) {
            throw new IllegalStateException(
                    "Could not complete cart transaction.", e);
        }
    }
}

