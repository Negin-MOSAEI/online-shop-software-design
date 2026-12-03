package org.example.model.vo;

import org.example.model.exception.ValidationException;

public final class ReviewContent {

    public static final int MAX_COMMENT_LENGTH = 500;

    private final int rating;
    private final String comment;

    public ReviewContent(int rating, String comment) {
        if (rating < 1 || rating > 5) {
            throw new ValidationException("Rating must be between 1 and 5.");
        }
        if (comment == null || comment.isBlank()) {
            throw new ValidationException("Comment cannot be empty.");
        }
        String trimmed = comment.trim();
        if (trimmed.length() > MAX_COMMENT_LENGTH) {
            throw new ValidationException("Comment cannot exceed " + MAX_COMMENT_LENGTH + " characters.");
        }
        this.rating = rating;
        this.comment = trimmed;
    }

    public int getRating() { return rating; }
    public String getComment() { return comment; }
}
