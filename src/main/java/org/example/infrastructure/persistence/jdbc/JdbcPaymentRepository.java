package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Payment;
import org.example.model.enums.PaymentStatus;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;
import org.example.model.vo.PaymentTransaction;
import org.example.repository.PaymentRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcPaymentRepository implements PaymentRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcPaymentRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public void save(Payment payment) {
        if (payment == null) {
            throw new ValidationException("Payment cannot be null.");
        }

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

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                try (PreparedStatement statement =
                             connection.prepareStatement(paymentSql)) {

                    statement.setString(1, payment.getId());
                    statement.setString(2, payment.getOrderId());
                    statement.setBigDecimal(
                            3, payment.getAmount().getAmount());
                    statement.setString(4, payment.getStatus().name());

                    statement.executeUpdate();
                }

                insertTransactions(
                        connection, transactionSql, payment);

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);

                if (e instanceof SQLException) {
                    throw new PersistenceException(
                            "Could not save payment.", e);
                }

                throw (RuntimeException) e;
            }

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not complete payment transaction.", e);
        }
    }

    @Override
    public Optional<Payment> findByOrderId(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }

        String sql = """
                SELECT id, order_id, amount, status
                FROM payments
                WHERE order_id = ?
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, orderId.trim());

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }

                String paymentId = result.getString("id");
                String savedOrderId = result.getString("order_id");
                Money amount = new Money(result.getBigDecimal("amount"));
                PaymentStatus status = PaymentStatus.valueOf(
                        result.getString("status"));

                List<PaymentTransaction> transactions =
                        findTransactions(connection, paymentId);

                return Optional.of(new Payment(
                        paymentId,
                        savedOrderId,
                        amount,
                        status,
                        transactions
                ));
            }

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not find payment.", e);
        }
    }

    @Override
    public void update(Payment payment) {
        if (payment == null) {
            throw new ValidationException("Payment cannot be null.");
        }

        String sql = """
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

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                try (PreparedStatement statement =
                             connection.prepareStatement(sql)) {

                    statement.setString(1, payment.getStatus().name());
                    statement.setString(2, payment.getId());

                    if (statement.executeUpdate() == 0) {
                        throw new NotFoundException(
                                "Payment not found: " + payment.getId());
                    }
                }

                insertTransactions(
                        connection, transactionSql, payment);

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollback(connection, e);

                if (e instanceof SQLException) {
                    throw new PersistenceException(
                            "Could not update payment.", e);
                }

                throw (RuntimeException) e;
            }

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not complete payment update transaction.", e);
        }
    }

    private void insertTransactions(
            Connection connection,
            String sql,
            Payment payment) throws SQLException {

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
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

    private List<PaymentTransaction> findTransactions(
            Connection connection,
            String paymentId) throws SQLException {

        String sql = """
                SELECT transaction_id, amount, created_at
                FROM payment_transactions
                WHERE payment_id = ?
                ORDER BY id
                """;

        List<PaymentTransaction> transactions = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, paymentId);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    transactions.add(new PaymentTransaction(
                            result.getString("transaction_id"),
                            new Money(result.getBigDecimal("amount")),
                            result.getTimestamp("created_at").toLocalDateTime()
                    ));
                }
            }
        }

        return transactions;
    }

    private void rollback(Connection connection, Exception exception) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            exception.addSuppressed(rollbackException);
        }
    }
}
