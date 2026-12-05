package org.example.repository;

import org.example.model.entity.Review;

import java.util.List;

public interface ReviewRepository {

    void save(Review review);

    List<Review> findByProductId(String productId);
}
