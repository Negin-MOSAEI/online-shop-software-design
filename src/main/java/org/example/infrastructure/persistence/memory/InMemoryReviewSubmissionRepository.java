package org.example.infrastructure.persistence.memory;

import org.example.model.entity.Product;
import org.example.model.entity.Review;
import org.example.model.exception.DomainException;
import org.example.repository.ProductRepository;
import org.example.repository.ReviewRepository;
import org.example.repository.ReviewSubmissionRepository;

import java.util.List;

public class InMemoryReviewSubmissionRepository
        implements ReviewSubmissionRepository {

    private final ProductRepository productRepository;
    private final ReviewRepository reviewRepository;

    public InMemoryReviewSubmissionRepository(
            ProductRepository productRepository,
            ReviewRepository reviewRepository) {

        if (productRepository == null || reviewRepository == null) {
            throw new DomainException("Repositories cannot be null.");
        }

        this.productRepository = productRepository;
        this.reviewRepository = reviewRepository;
    }

    @Override
    public void saveReviewAndUpdateRating(Review review) {
        if (review == null) {
            throw new DomainException("Review cannot be null.");
        }

        Product product = productRepository.findById(review.getProductId())
                .orElseThrow(() -> new DomainException("Product not found."));

        List<Review> existingReviews =
                reviewRepository.findByProductId(review.getProductId());

        double totalRating = review.getContent().getRating();

        for (Review existingReview : existingReviews) {
            totalRating += existingReview.getContent().getRating();
        }

        int reviewCount = existingReviews.size() + 1;
        double averageRating = Math.round(
                (totalRating / reviewCount) * 100.0
        ) / 100.0;

        product.updateRatingSummary(averageRating, reviewCount);

        // Update the product summary before storing the new review.
        productRepository.update(product);
        reviewRepository.save(review);
    }
}
