package org.example.repository;

import org.example.model.entity.Review;

public interface ReviewSubmissionRepository {

    void saveReviewAndUpdateRating(Review review);
}
