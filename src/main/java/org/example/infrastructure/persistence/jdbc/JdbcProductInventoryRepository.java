package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Product;
import org.example.model.exception.DomainException;
import org.example.model.vo.StockChange;
import org.example.repository.ProductInventoryRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Timestamp;

public class JdbcProductInventoryRepository
        implements ProductInventoryRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcProductInventoryRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    private static final String INSERT_PRODUCT = """
            INSERT INTO products (
                id, category_id, name, description, brand,
                price, stock_quantity, active, created_at,
                average_rating, review_count, view_count
            )
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
            """;

    private static final String INSERT_STOCK_CHANGE = """
            INSERT INTO stock_changes (
                product_id, quantity_change, reason, created_at
            )
            VALUES (?, ?, ?, ?)
            """;

    @Override
    public void saveWithInitialStock(
            Product product,
            StockChange initialStockChange) {

        validate(product, initialStockChange);

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                insertProduct(connection, product);

                if (initialStockChange != null) {
                    insertStockChange(connection, initialStockChange);
                }

                connection.commit();

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                if (exception instanceof SQLException) {
                    throw new IllegalStateException(
                            "Could not save product and initial stock.",
                            exception
                    );
                }

                throw (RuntimeException) exception;
            }

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Could not complete product creation transaction.",
                    exception
            );
        }
    }

    private void insertProduct(
            Connection connection,
            Product product) throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(INSERT_PRODUCT)) {

            statement.setString(1, product.getId());
            statement.setString(2, product.getCategoryId());
            statement.setString(3, product.getName());
            statement.setString(4, product.getDescription());
            statement.setString(5, product.getBrand());
            statement.setBigDecimal(6, product.getPrice().getAmount());
            statement.setInt(7, product.getStockQuantity());
            statement.setBoolean(8, product.isActive());
            statement.setTimestamp(
                    9, Timestamp.valueOf(product.getCreatedAt()));
            statement.setBigDecimal(
                    10, java.math.BigDecimal.valueOf(product.getAverageRating()));
            statement.setInt(11, product.getReviewCount());
            statement.setLong(12, product.getViewCount());

            statement.executeUpdate();
        }
    }

    private void insertStockChange(
            Connection connection,
            StockChange change) throws SQLException {

        try (PreparedStatement statement =
                     connection.prepareStatement(INSERT_STOCK_CHANGE)) {

            statement.setString(1, change.getProductId());
            statement.setInt(2, change.getQuantityChange());
            statement.setString(3, change.getReason());
            statement.setTimestamp(
                    4, Timestamp.valueOf(change.getCreatedAt()));

            statement.executeUpdate();
        }
    }

    private void validate(Product product, StockChange change) {
        if (product == null) {
            throw new DomainException("Product cannot be null.");
        }

        if (change != null
                && (!product.getId().equals(change.getProductId())
                || change.getQuantityChange() != product.getStockQuantity())) {
            throw new DomainException(
                    "Initial stock change does not match the product."
            );
        }
    }
}
