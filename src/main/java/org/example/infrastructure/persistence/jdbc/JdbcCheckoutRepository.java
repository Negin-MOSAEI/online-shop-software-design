package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;
import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.exception.ValidationException;
import org.example.model.vo.CartItem;
import org.example.model.vo.OrderItem;
import org.example.model.vo.PaymentTransaction;
import org.example.repository.CheckoutRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

public class JdbcCheckoutRepository implements CheckoutRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcCheckoutRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public void completeCheckout(
            String userId,
            List<CartItem> cartItems,
            Order order,
            Payment payment) {

        validateCheckout(userId, cartItems, order, payment);

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                // Lock the cart so another checkout cannot modify it
                // while this checkout is being completed.
                String cartId = lockUserCart(connection, userId);

                // Re-read the cart after acquiring its row lock.
                // This prevents checkout from using stale cart contents.
                Map<String, Integer> quantities = aggregateCartItems(cartItems);
                Map<String, Integer> storedQuantities =
                        loadCartQuantities(connection, cartId);

                if (!quantities.equals(storedQuantities)) {
                    throw new IllegalStateException(
                            "Cart changed during checkout. Please try again.");
                }

                decreaseStock(connection, quantities, order.getId());

                saveOrder(connection, order);
                savePayment(connection, payment);

                clearCart(connection, cartId);

                // All checkout changes become visible together.
                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);

                if (e instanceof SQLException) {
                    throw new PersistenceException(
                            "Could not complete checkout.", e);
                }

                throw (RuntimeException) e;
            }

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not open checkout database transaction.", e);
        }
    }

    private void validateCheckout(
            String userId,
            List<CartItem> cartItems,
            Order order,
            Payment payment) {

        if (userId == null || userId.isBlank()) {
            throw new ValidationException("User ID cannot be empty.");
        }
        if (cartItems == null || cartItems.isEmpty()) {
            throw new ValidationException("Cart cannot be empty.");
        }
        if (order == null) {
            throw new ValidationException("Order cannot be null.");
        }
        if (payment == null) {
            throw new ValidationException("Payment cannot be null.");
        }
        if (!order.getUserId().equals(userId.trim())) {
            throw new ValidationException(
                    "Order user does not match checkout user.");
        }
        if (!payment.getOrderId().equals(order.getId())) {
            throw new ValidationException(
                    "Payment order ID does not match the order.");
        }
        if (payment.getAmount().compareTo(order.getTotalAmount()) != 0) {
            throw new ValidationException(
                    "Payment amount does not match order total.");
        }

        // Ensure the order contains exactly the products and quantities
        // that are being removed from the cart.
        Map<String, Integer> cartQuantities =
                aggregateCartItems(cartItems);

        Map<String, Integer> orderQuantities = new TreeMap<>();

        for (OrderItem item : order.getItems()) {
            orderQuantities.merge(
                    item.getProductId(),
                    item.getQuantity(),
                    Integer::sum
            );
        }

        if (!cartQuantities.equals(orderQuantities)) {
            throw new ValidationException(
                    "Order items do not match cart items.");
        }
    }

    private Map<String, Integer> aggregateCartItems(
            List<CartItem> cartItems) {

        Map<String, Integer> quantities = new TreeMap<>();

        for (CartItem item : cartItems) {
            if (item == null) {
                throw new ValidationException(
                        "Cart cannot contain a null item.");
            }

            quantities.merge(
                    item.getProductId(),
                    item.getQuantity(),
                    Integer::sum
            );
        }

        return quantities;
    }

    private String lockUserCart(
            Connection connection,
            String userId) throws SQLException {

        String sql = """
                SELECT id
                FROM carts
                WHERE user_id = ?
                FOR UPDATE
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, userId.trim());

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new NotFoundException(
                            "Cart not found for user: " + userId);
                }

                return result.getString("id");
            }
        }
    }

    private Map<String, Integer> loadCartQuantities(
            Connection connection,
            String cartId) throws SQLException {

        String sql = """
                SELECT product_id, quantity
                FROM cart_items
                WHERE cart_id = ?
                ORDER BY product_id
                """;

        Map<String, Integer> quantities = new TreeMap<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, cartId);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    quantities.put(
                            result.getString("product_id"),
                            result.getInt("quantity")
                    );
                }
            }
        }

        return quantities;
    }

    private void decreaseStock(
            Connection connection,
            Map<String, Integer> quantities,
            String orderId) throws SQLException {

        String updateSql = """
                UPDATE products
                SET stock_quantity = stock_quantity - ?
                WHERE id = ?
                  AND active = TRUE
                  AND stock_quantity >= ?
                """;

        String historySql = """
                INSERT INTO stock_changes (
                    product_id, quantity_change, reason, created_at
                )
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement updateStatement =
                     connection.prepareStatement(updateSql);
             PreparedStatement historyStatement =
                     connection.prepareStatement(historySql)) {

            for (Map.Entry<String, Integer> entry : quantities.entrySet()) {
                String productId = entry.getKey();
                int quantity = entry.getValue();

                updateStatement.setInt(1, quantity);
                updateStatement.setString(2, productId);
                updateStatement.setInt(3, quantity);

                if (updateStatement.executeUpdate() == 0) {
                    throw new IllegalStateException(
                            "Product is inactive, unavailable, or has "
                                    + "insufficient stock: " + productId);
                }

                historyStatement.setString(1, productId);
                historyStatement.setInt(2, -quantity);
                historyStatement.setString(
                        3, "Order checkout: " + orderId);
                historyStatement.setTimestamp(
                        4, Timestamp.valueOf(LocalDateTime.now()));

                historyStatement.executeUpdate();
            }
        }
    }

    private void saveOrder(
            Connection connection,
            Order order) throws SQLException {

        String orderSql = """
                INSERT INTO orders (
                    id, user_id, total_amount, status, created_at,
                    recipient_name, phone_number, province,
                    city, street, postal_code
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        String itemSql = """
                INSERT INTO order_items (
                    order_id, product_id, product_name,
                    unit_price, quantity
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(orderSql)) {

            var address = order.getShippingAddress();

            statement.setString(1, order.getId());
            statement.setString(2, order.getUserId());
            statement.setBigDecimal(
                    3, order.getTotalAmount().getAmount());
            statement.setString(4, order.getStatus().name());
            statement.setTimestamp(
                    5, Timestamp.valueOf(order.getCreatedAt()));
            statement.setString(6, address.getRecipientName());
            statement.setString(7, address.getPhoneNumber());
            statement.setString(8, address.getProvince());
            statement.setString(9, address.getCity());
            statement.setString(10, address.getStreet());
            statement.setString(11, address.getPostalCode());

            statement.executeUpdate();
        }

        try (PreparedStatement statement =
                     connection.prepareStatement(itemSql)) {

            for (OrderItem item : order.getItems()) {
                statement.setString(1, order.getId());
                statement.setString(2, item.getProductId());
                statement.setString(3, item.getProductName());
                statement.setBigDecimal(
                        4, item.getUnitPrice().getAmount());
                statement.setInt(5, item.getQuantity());

                statement.addBatch();
            }

            statement.executeBatch();
        }
    }

    private void savePayment(
            Connection connection,
            Payment payment) throws SQLException {

        String paymentSql = """
                INSERT INTO payments (id, order_id, amount, status)
                VALUES (?, ?, ?, ?)
                """;

        String transactionSql = """
                INSERT INTO payment_transactions (
                    payment_id, transaction_id, amount, created_at
                )
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(paymentSql)) {

            statement.setString(1, payment.getId());
            statement.setString(2, payment.getOrderId());
            statement.setBigDecimal(
                    3, payment.getAmount().getAmount());
            statement.setString(4, payment.getStatus().name());

            statement.executeUpdate();
        }

        try (PreparedStatement statement =
                     connection.prepareStatement(transactionSql)) {

            for (PaymentTransaction transaction : payment.getTransactions()) {
                statement.setString(1, payment.getId());
                statement.setString(2, transaction.getTransactionId());
                statement.setBigDecimal(
                        3, transaction.getAmount().getAmount());
                statement.setTimestamp(
                        4, Timestamp.valueOf(transaction.getCreatedAt()));

                statement.addBatch();
            }

            statement.executeBatch();
        }
    }

    private void clearCart(
            Connection connection,
            String cartId) throws SQLException {

        String sql = """
                DELETE FROM cart_items
                WHERE cart_id = ?
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, cartId);
            statement.executeUpdate();
        }
    }

    private void rollback(
            Connection connection,
            Exception exception) {

        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            exception.addSuppressed(rollbackException);
        }
    }
}
