package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Product;
import org.example.model.vo.Money;
import org.example.repository.ProductRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcProductRepository implements ProductRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcProductRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    private static final String SELECT_COLUMNS = """
            id, category_id, name, description, brand,
            price, stock_quantity, active, created_at,
            average_rating, review_count, view_count
            """;

    @Override
    public void save(Product product) {
        String sql = """
                INSERT INTO products (
                    id, category_id, name, description, brand,
                    price, stock_quantity, active, created_at,
                    average_rating, review_count, view_count
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            bindProduct(statement, product);
            statement.executeUpdate();

        } catch (SQLException e) {
            throw new PersistenceException("Could not save product.", e);
        }
    }

    @Override
    public Optional<Product> findById(String id) {
        String sql = "SELECT " + SELECT_COLUMNS + " FROM products WHERE id = ?";

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapProduct(result));
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not find product.", e);
        }
    }

    @Override
    public List<Product> findAll() {
        String sql = "SELECT " + SELECT_COLUMNS
                + " FROM products ORDER BY created_at DESC";

        List<Product> products = new ArrayList<>();

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                products.add(mapProduct(result));
            }

            return products;

        } catch (SQLException e) {
            throw new PersistenceException("Could not retrieve products.", e);
        }
    }

    @Override
    public void update(Product product) {
        String sql = """
                UPDATE products
                SET category_id = ?,
                    name = ?,
                    description = ?,
                    brand = ?,
                    price = ?,
                    active = ?
                WHERE id = ?
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, product.getCategoryId());
            statement.setString(2, product.getName());
            statement.setString(3, product.getDescription());
            statement.setString(4, product.getBrand());
            statement.setBigDecimal(5, product.getPrice().getAmount());
            statement.setBoolean(6, product.isActive());
            statement.setString(7, product.getId());

            if (statement.executeUpdate() == 0) {
                throw new NotFoundException(
                        "Product not found: " + product.getId());
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not update product details.", e);
        }
    }

    @Override
    public void incrementViewCount(String id) {
        String sql = """
                UPDATE products
                SET view_count = view_count + 1
                WHERE id = ?
                  AND view_count < 9223372036854775807
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            if (statement.executeUpdate() == 0) {
                throw new IllegalStateException(
                        "Product not found or view count limit reached: " + id);
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not increment product view count.", e);
        }
    }
    private void bindProduct(
            PreparedStatement statement, Product product) throws SQLException {

        statement.setString(1, product.getId());
        statement.setString(2, product.getCategoryId());
        statement.setString(3, product.getName());
        statement.setString(4, product.getDescription());
        statement.setString(5, product.getBrand());
        statement.setBigDecimal(6, product.getPrice().getAmount());
        statement.setInt(7, product.getStockQuantity());
        statement.setBoolean(8, product.isActive());
        statement.setTimestamp(9, Timestamp.valueOf(product.getCreatedAt()));
        statement.setBigDecimal(10,
                java.math.BigDecimal.valueOf(product.getAverageRating()));
        statement.setInt(11, product.getReviewCount());
        statement.setLong(12, product.getViewCount());
    }

    private Product mapProduct(ResultSet result) throws SQLException {
        return new Product(
                result.getString("id"),
                result.getString("name"),
                result.getString("description"),
                result.getString("brand"),
                new Money(result.getBigDecimal("price")),
                result.getString("category_id"),
                result.getInt("stock_quantity"),
                result.getBoolean("active"),
                result.getTimestamp("created_at").toLocalDateTime(),
                result.getBigDecimal("average_rating").doubleValue(),
                result.getInt("review_count"),
                result.getLong("view_count")
        );
    }
}
