package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;
import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.exception.ValidationException;
import org.example.model.vo.PaymentTransaction;
import org.example.repository.PaymentConfirmationRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;

public class JdbcPaymentConfirmationRepository
        implements PaymentConfirmationRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcPaymentConfirmationRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public void confirmPayment(Payment payment, Order order) {
        if (payment == null || order == null) {
            throw new ValidationException(
                    "Payment and order cannot be null.");
        }

        if (!payment.getOrderId().equals(order.getId())) {
            throw new ValidationException(
                    "Payment and order IDs do not match.");
        }

        String paymentSql = """
                UPDATE payments
                SET status = ?
                WHERE id = ?
                """;

        String transactionSql = """
                INSERT INTO payment_transactions (
                    payment_id, transaction_id, amount, created_at
                )
                VALUES (?, ?, ?, ?)
                ON CONFLICT (payment_id, transaction_id) DO NOTHING
                """;

        String orderSql = """
                UPDATE orders
                SET status = 'CONFIRMED'
                WHERE id = ? AND status = 'PENDING'
                """;

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                // Step 1: Update payment status.
                try (PreparedStatement statement =
                             connection.prepareStatement(paymentSql)) {

                    statement.setString(1, payment.getStatus().name());
                    statement.setString(2, payment.getId());

                    if (statement.executeUpdate() != 1) {
                        throw new NotFoundException(
                                "Payment not found: " + payment.getId());
                    }
                }

                // Step 2: Persist payment transactions.
                try (PreparedStatement statement =
                             connection.prepareStatement(transactionSql)) {

                    for (PaymentTransaction transaction
                            : payment.getTransactions()) {

                        statement.setString(1, payment.getId());
                        statement.setString(
                                2, transaction.getTransactionId());
                        statement.setBigDecimal(
                                3, transaction.getAmount().getAmount());
                        statement.setTimestamp(
                                4, Timestamp.valueOf(
                                        transaction.getCreatedAt()));

                        statement.addBatch();
                    }

                    statement.executeBatch();
                }

                // Step 3: Confirm the order only if it is still pending.
                try (PreparedStatement statement =
                             connection.prepareStatement(orderSql)) {

                    statement.setString(1, order.getId());

                    if (statement.executeUpdate() != 1) {
                        throw new IllegalStateException(
                                "Order is not pending or does not exist: "
                                        + order.getId());
                    }
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                if (e instanceof SQLException) {
                    throw new PersistenceException(
                            "Could not confirm payment.", e);
                }

                throw (RuntimeException) e;
            }

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not complete payment confirmation transaction.",
                    e
            );
        }
    }
}
