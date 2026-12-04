package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Review;
import org.example.model.vo.ReviewContent;
import org.example.repository.ReviewRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

public class JdbcReviewRepository implements ReviewRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcReviewRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public void save(Review review) {
        if (review == null) {
            throw new IllegalArgumentException("Review cannot be null.");
        }

        String sql = """
                INSERT INTO reviews (
                    id, user_id, product_id, rating, comment, created_at
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, review.getId());
            statement.setString(2, review.getUserId());
            statement.setString(3, review.getProductId());
            statement.setInt(4, review.getContent().getRating());
            statement.setString(5, review.getContent().getComment());
            statement.setTimestamp(
                    6, Timestamp.valueOf(review.getCreatedAt()));

            statement.executeUpdate();

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Could not save review.", exception);
        }
    }

    @Override
    public List<Review> findByProductId(String productId) {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException(
                    "Product ID cannot be empty.");
        }

        String sql = """
                SELECT id, user_id, product_id, rating, comment, created_at
                FROM reviews
                WHERE product_id = ?
                ORDER BY created_at ASC, id ASC
                """;

        List<Review> reviews = new ArrayList<>();

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, productId.trim());

            try (ResultSet resultSet = statement.executeQuery()) {
                while (resultSet.next()) {
                    ReviewContent content = new ReviewContent(
                            resultSet.getInt("rating"),
                            resultSet.getString("comment")
                    );

                    Review review = new Review(
                            resultSet.getString("id"),
                            resultSet.getString("user_id"),
                            resultSet.getString("product_id"),
                            content,
                            resultSet.getTimestamp("created_at")
                                    .toLocalDateTime()
                    );

                    reviews.add(review);
                }
            }

            return List.copyOf(reviews);

        } catch (SQLException exception) {
            throw new IllegalStateException(
                    "Could not retrieve product reviews.", exception);
        }
    }
}
