package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;
import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.repository.CancellationRepository;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * Performs order cancellation, stock restoration and simulated refund
 * in one database transaction.
 */
public class JdbcCancellationRepository implements CancellationRepository {

    private final ConnectionProvider connectionProvider;

    public JdbcCancellationRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null."
            );
        }

        this.connectionProvider = connectionProvider;
    }

    @Override
    public boolean cancelAndRestock(
            String orderId,
            String refundTransactionId
    ) {
        if (orderId == null || orderId.isBlank()) {
            throw new IllegalArgumentException("Order ID cannot be empty.");
        }

        if (refundTransactionId == null || refundTransactionId.isBlank()) {
            throw new IllegalArgumentException(
                    "Refund transaction ID cannot be empty."
            );
        }

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                String orderStatus = lockOrder(connection, orderId.trim());

                // A repeated cancellation must never restore stock twice.
                if ("CANCELLED".equals(orderStatus)) {
                    connection.rollback();
                    return false;
                }

                if (!"PENDING".equals(orderStatus)
                        && !"CONFIRMED".equals(orderStatus)) {
                    throw new IllegalStateException(
                            "Order cannot be cancelled from status: "
                                    + orderStatus
                    );
                }

                List<OrderItemRow> items =
                        loadOrderItems(connection, orderId.trim());

                if (items.isEmpty()) {
                    throw new IllegalStateException(
                            "Cannot cancel an order without items."
                    );
                }

                restoreStock(connection, orderId.trim(), items);

                refundSuccessfulPayment(
                        connection,
                        orderId.trim(),
                        orderStatus,
                        refundTransactionId.trim()
                );

                updateOrderStatus(connection, orderId.trim());

                connection.commit();
                return true;

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                if (exception instanceof SQLException sqlException) {
                    throw new PersistenceException(
                            "Order cancellation transaction failed.",
                            sqlException
                    );
                }

                throw (RuntimeException) exception;
            }

        } catch (SQLException exception) {
            throw new PersistenceException(
                    "Could not access the database for order cancellation.",
                    exception
            );
        }
    }

    private String lockOrder(Connection connection, String orderId)
            throws SQLException {

        String sql = """
                SELECT status
                FROM orders
                WHERE id = ?
                FOR UPDATE
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, orderId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new NotFoundException(
                            "Order not found: " + orderId
                    );
                }

                return result.getString("status");
            }
        }
    }

    private List<OrderItemRow> loadOrderItems(
            Connection connection,
            String orderId
    ) throws SQLException {

        String sql = """
                SELECT product_id, SUM(quantity) AS total_quantity
                FROM order_items
                WHERE order_id = ?
                GROUP BY product_id
                """;

        List<OrderItemRow> items = new ArrayList<>();

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, orderId);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    items.add(new OrderItemRow(
                            result.getString("product_id"),
                            result.getInt("total_quantity")
                    ));
                }
            }
        }

        return items;
    }

    private void restoreStock(
            Connection connection,
            String orderId,
            List<OrderItemRow> items
    ) throws SQLException {

        String updateStockSql = """
                UPDATE products
                SET stock_quantity = stock_quantity + ?
                WHERE id = ?
                """;

        String insertHistorySql = """
                INSERT INTO stock_changes(
                    product_id,
                    quantity_change,
                    reason,
                    created_at
                )
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement updateStock =
                     connection.prepareStatement(updateStockSql);
             PreparedStatement insertHistory =
                     connection.prepareStatement(insertHistorySql)) {

            for (OrderItemRow item : items) {
                if (item.quantity() <= 0) {
                    throw new IllegalStateException(
                            "Invalid order item quantity."
                    );
                }

                updateStock.setInt(1, item.quantity());
                updateStock.setString(2, item.productId());

                if (updateStock.executeUpdate() != 1) {
                    throw new NotFoundException(
                            "Product not found while restoring stock: "
                                    + item.productId()
                    );
                }

                insertHistory.setString(1, item.productId());
                insertHistory.setInt(2, item.quantity());
                insertHistory.setString(
                        3,
                        "Order cancellation: " + orderId
                );
                insertHistory.setTimestamp(
                        4,
                        Timestamp.valueOf(LocalDateTime.now())
                );

                insertHistory.executeUpdate();
            }
        }
    }

    private void refundSuccessfulPayment(
            Connection connection,
            String orderId,
            String orderStatus,
            String refundTransactionId
    ) throws SQLException {

        String selectPaymentSql = """
                SELECT id, amount, status
                FROM payments
                WHERE order_id = ?
                FOR UPDATE
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(selectPaymentSql)) {

            statement.setString(1, orderId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new NotFoundException(
                            "Payment record not found for order: " + orderId
                    );
                }

                String paymentId = result.getString("id");
                BigDecimal amount = result.getBigDecimal("amount");
                String paymentStatus = result.getString("status");

                if ("REFUNDED".equals(paymentStatus)) {
                    throw new IllegalStateException(
                            "Payment is already refunded while order "
                                    + "is not cancelled: " + orderId
                    );
                }

                if ("CONFIRMED".equals(orderStatus)
                        && !"SUCCESSFUL".equals(paymentStatus)) {
                    throw new IllegalStateException(
                            "A confirmed order must have a successful payment."
                    );
                }

                if (!"SUCCESSFUL".equals(paymentStatus)) {
                    // PENDING or FAILED payment: no refund is necessary.
                    return;
                }

                updatePaymentAsRefunded(
                        connection,
                        paymentId
                );

                insertRefundTransaction(
                        connection,
                        paymentId,
                        refundTransactionId,
                        amount
                );
            }
        }
    }

    private void updatePaymentAsRefunded(
            Connection connection,
            String paymentId
    ) throws SQLException {

        String sql = """
                UPDATE payments
                SET status = 'REFUNDED'
                WHERE id = ?
                  AND status = 'SUCCESSFUL'
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, paymentId);

            if (statement.executeUpdate() != 1) {
                throw new IllegalStateException(
                        "Payment status changed during cancellation."
                );
            }
        }
    }

    private void insertRefundTransaction(
            Connection connection,
            String paymentId,
            String transactionId,
            BigDecimal amount
    ) throws SQLException {

        String sql = """
                INSERT INTO payment_transactions(
                    payment_id,
                    transaction_id,
                    amount,
                    created_at
                )
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, paymentId);
            statement.setString(2, transactionId);
            statement.setBigDecimal(3, amount);
            statement.setTimestamp(
                    4,
                    Timestamp.valueOf(LocalDateTime.now())
            );

            statement.executeUpdate();
        }
    }

    private void updateOrderStatus(
            Connection connection,
            String orderId
    ) throws SQLException {

        String sql = """
                UPDATE orders
                SET status = 'CANCELLED'
                WHERE id = ?
                  AND status IN ('PENDING', 'CONFIRMED')
                """;

        try (PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, orderId);

            if (statement.executeUpdate() != 1) {
                throw new IllegalStateException(
                        "Order status changed during cancellation."
                );
            }
        }
    }

    private record OrderItemRow(String productId, int quantity) {
    }
}
