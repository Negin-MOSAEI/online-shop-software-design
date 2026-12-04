package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;
import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Product;
import org.example.model.exception.DomainException;
import org.example.model.vo.StockChange;
import org.example.repository.StockChangeRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class JdbcStockChangeRepository implements StockChangeRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcStockChangeRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public void changeStock(Product product, StockChange change) {
        validateProductAndChange(product, change);

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                int currentStock = findCurrentStockForUpdate(
                        connection,
                        product.getId()
                );

                long updatedStock =
                        (long) currentStock + change.getQuantityChange();

                if (updatedStock < 0) {
                    throw new DomainException("Insufficient stock.");
                }

                if (updatedStock > Integer.MAX_VALUE) {
                    throw new DomainException("Stock exceeds limit.");
                }

                updateStock(connection, product.getId(), (int) updatedStock);
                insertChange(connection, change);

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection);
                throw e;
            }

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not change product stock.",
                    e
            );
        }
    }

    @Override
    public void record(StockChange change) {
        if (change == null) {
            throw new DomainException("Stock change cannot be null.");
        }

        try (Connection connection = connectionProvider.getConnection()) {
            insertChange(connection, change);
        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not record stock change.",
                    e
            );
        }
    }

    @Override
    public List<StockChange> findByProductId(String productId) {
        String sql = """
                SELECT product_id, quantity_change, reason, created_at
                FROM stock_changes
                WHERE product_id = ?
                ORDER BY created_at ASC, id ASC
                """;

        List<StockChange> changes = new ArrayList<>();

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, productId);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    changes.add(new StockChange(
                            result.getString("product_id"),
                            result.getInt("quantity_change"),
                            result.getString("reason"),
                            result.getTimestamp("created_at").toLocalDateTime()
                    ));
                }
            }

            return List.copyOf(changes);

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not load stock history.",
                    e
            );
        }
    }

    private int findCurrentStockForUpdate(
            Connection connection,
            String productId) throws SQLException {

        String sql = """
                SELECT stock_quantity
                FROM products
                WHERE id = ?
                FOR UPDATE
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, productId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new NotFoundException("Product not found.");
                }

                return result.getInt("stock_quantity");
            }
        }
    }

    private void updateStock(
            Connection connection,
            String productId,
            int updatedStock) throws SQLException {

        String sql = """
                UPDATE products
                SET stock_quantity = ?
                WHERE id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, updatedStock);
            statement.setString(2, productId);

            if (statement.executeUpdate() != 1) {
                throw new SQLException("Product stock was not updated.");
            }
        }
    }

    private void insertChange(
            Connection connection,
            StockChange change) throws SQLException {

        String sql = """
                INSERT INTO stock_changes (
                    product_id, quantity_change, reason, created_at
                )
                VALUES (?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, change.getProductId());
            statement.setInt(2, change.getQuantityChange());
            statement.setString(3, change.getReason());
            statement.setTimestamp(
                    4,
                    Timestamp.valueOf(change.getCreatedAt())
            );

            statement.executeUpdate();
        }
    }

    private void validateProductAndChange(Product product, StockChange change) {
        if (product == null || change == null) {
            throw new DomainException("Product and stock change cannot be null.");
        }

        if (!product.getId().equals(change.getProductId())) {
            throw new DomainException(
                    "Stock change belongs to a different product."
            );
        }
    }

    private void rollbackQuietly(Connection connection) {
        try {
            connection.rollback();
        } catch (SQLException ignored) {
            // Preserve the original exception.
        }
    }
}
