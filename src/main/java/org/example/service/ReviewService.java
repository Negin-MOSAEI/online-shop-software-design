package org.example.service;

import org.example.model.entity.Product;
import org.example.model.entity.Review;
import org.example.model.entity.User;
import org.example.model.exception.DomainException;
import org.example.model.exception.UnauthorizedException;
import org.example.model.vo.ReviewContent;
import org.example.repository.ProductRepository;
import org.example.repository.ReviewRepository;
import org.example.repository.ReviewSubmissionRepository;
import org.example.service.port.IdGenerator;

import java.util.List;

public class ReviewService {
    private final ReviewRepository reviewRepository;
    private final ReviewSubmissionRepository reviewSubmissionRepository;
    private final ProductPurchaseVerifier purchaseVerifier;
    private final CatalogService catalogService;
    private final IdGenerator idGenerator;

    public ReviewService(ReviewRepository reviewRepository,
                         ReviewSubmissionRepository reviewSubmissionRepository,
                         ProductPurchaseVerifier purchaseVerifier,
                         CatalogService catalogService,
                         IdGenerator idGenerator) {
        if (reviewRepository == null || reviewSubmissionRepository == null
                || purchaseVerifier == null || catalogService == null
                || idGenerator == null) {
            throw new DomainException("Dependencies cannot be null.");
        }
        this.reviewRepository = reviewRepository;
        this.reviewSubmissionRepository = reviewSubmissionRepository;
        this.purchaseVerifier = purchaseVerifier;
        this.catalogService = catalogService;
        this.idGenerator = idGenerator;
    }

public Review addReview(
            User user, String productId, int rating, String comment) {

        if (user == null) {
            throw new UnauthorizedException("User must be logged in to add a review.");
        }

        if (!purchaseVerifier.hasPurchased(user.getId(), productId)) {
            throw new DomainException(
                    "You can only review products you have purchased.");
        }

        Product product = catalogService.getProductById(productId);
        ReviewContent content = new ReviewContent(rating, comment);

        Review review = new Review(
                idGenerator.generate(),
                user.getId(),
                product.getId(),
                content
        );

        reviewSubmissionRepository.saveReviewAndUpdateRating(review);

        return review;
    }

public List<Review> getProductReviews(String productId) {
        Product product = catalogService.getProductByIdIncludingInactive(productId);

        return reviewRepository.findByProductId(product.getId());
    }
}