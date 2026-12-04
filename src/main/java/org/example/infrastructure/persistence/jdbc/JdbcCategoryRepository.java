package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Category;
import org.example.repository.CategoryRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public class JdbcCategoryRepository implements CategoryRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcCategoryRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public void save(Category category) {
        String sql = """
                INSERT INTO categories (id, name, description, active)
                VALUES (?, ?, ?, ?)
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, category.getId());
            statement.setString(2, category.getName());
            statement.setString(3, category.getDescription());
            statement.setBoolean(4, category.isActive());

            statement.executeUpdate();

        } catch (SQLException e) {
            throw new PersistenceException("Could not save category.", e);
        }
    }

    @Override
    public Optional<Category> findById(String id) {
        String sql = """
                SELECT id, name, description, active
                FROM categories
                WHERE id = ?
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }

                return Optional.of(mapCategory(result));
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not find category.", e);
        }
    }

    @Override
    public List<Category> findAll() {
        String sql = """
                SELECT id, name, description, active
                FROM categories
                ORDER BY name
                """;

        List<Category> categories = new ArrayList<>();

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                categories.add(mapCategory(result));
            }

            return categories;

        } catch (SQLException e) {
            throw new PersistenceException("Could not retrieve categories.", e);
        }
    }

    @Override
    public void update(Category category) {
        String sql = """
                UPDATE categories
                SET name = ?, description = ?, active = ?
                WHERE id = ?
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, category.getName());
            statement.setString(2, category.getDescription());
            statement.setBoolean(3, category.isActive());
            statement.setString(4, category.getId());

            if (statement.executeUpdate() == 0) {
                throw new NotFoundException("Category not found.");
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not update category.", e);
        }
    }

    private Category mapCategory(ResultSet result) throws SQLException {
        Category category = new Category(
                result.getString("id"),
                result.getString("name"),
                result.getString("description")
        );

        if (!result.getBoolean("active")) {
            category.deactivate();
        }

        return category;
    }
}
