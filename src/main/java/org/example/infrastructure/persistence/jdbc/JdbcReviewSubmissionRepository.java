package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;
import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Review;
import org.example.model.exception.DomainException;
import org.example.repository.ReviewSubmissionRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;

public class JdbcReviewSubmissionRepository
        implements ReviewSubmissionRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcReviewSubmissionRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    @Override
    public void saveReviewAndUpdateRating(Review review) {
        if (review == null) {
            throw new DomainException("Review cannot be null.");
        }

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                lockProduct(connection, review.getProductId());
                insertReview(connection, review);

                RatingSummary summary =
                        calculateRatingSummary(connection, review.getProductId());

                updateProductRating(
                        connection,
                        review.getProductId(),
                        summary.averageRating(),
                        summary.reviewCount()
                );

                connection.commit();

            } catch (SQLException | RuntimeException exception) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    exception.addSuppressed(rollbackException);
                }

                if (exception instanceof SQLException) {
                    throw new PersistenceException(
                            "Could not save review and update product rating.",
                            exception
                    );
                }

                throw (RuntimeException) exception;
            }

        } catch (SQLException exception) {
            throw new PersistenceException(
                    "Could not complete review submission transaction.",
                    exception
            );
        }
    }

    private void lockProduct(
            Connection connection,
            String productId) throws SQLException {

        String sql = """
                SELECT id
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
            }
        }
    }

    private void insertReview(
            Connection connection,
            Review review) throws SQLException {

        String sql = """
                INSERT INTO reviews (
                    id, user_id, product_id, rating, comment, created_at
                )
                VALUES (?, ?, ?, ?, ?, ?)
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, review.getId());
            statement.setString(2, review.getUserId());
            statement.setString(3, review.getProductId());
            statement.setInt(4, review.getContent().getRating());
            statement.setString(5, review.getContent().getComment());
            statement.setTimestamp(
                    6, Timestamp.valueOf(review.getCreatedAt()));

            statement.executeUpdate();
        }
    }

    private RatingSummary calculateRatingSummary(
            Connection connection,
            String productId) throws SQLException {

        String sql = """
                SELECT AVG(rating) AS average_rating, COUNT(*) AS review_count
                FROM reviews
                WHERE product_id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, productId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("Could not calculate product rating.");
                }

                double average = result.getDouble("average_rating");
                int count = result.getInt("review_count");

                double roundedAverage =
                        Math.round(average * 100.0) / 100.0;

                return new RatingSummary(roundedAverage, count);
            }
        }
    }

    private void updateProductRating(
            Connection connection,
            String productId,
            double averageRating,
            int reviewCount) throws SQLException {

        String sql = """
                UPDATE products
                SET average_rating = ?, review_count = ?
                WHERE id = ?
                """;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setBigDecimal(
                    1, java.math.BigDecimal.valueOf(averageRating));
            statement.setInt(2, reviewCount);
            statement.setString(3, productId);

            if (statement.executeUpdate() != 1) {
                throw new SQLException("Product rating was not updated.");
            }
        }
    }

    private record RatingSummary(double averageRating, int reviewCount) {
    }
}
