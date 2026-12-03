package org.example.infrastructure.persistence.memory;

import org.example.model.entity.Review;
import org.example.repository.ReviewRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class InMemoryReviewRepository implements ReviewRepository {

    private final Map<String, List<Review>> reviewsByProductId =
            new LinkedHashMap<>();

    @Override
    public void save(Review review) {
        if (review == null) {
            throw new IllegalArgumentException("Review cannot be null.");
        }

        reviewsByProductId
                .computeIfAbsent(review.getProductId(), key -> new ArrayList<>())
                .add(review);
    }

    @Override
    public List<Review> findByProductId(String productId) {
        if (productId == null || productId.isBlank()) {
            throw new IllegalArgumentException(
                    "Product ID cannot be empty.");
        }

        List<Review> reviews = reviewsByProductId.get(productId.trim());

        return reviews == null ? List.of() : List.copyOf(reviews);
    }
}
