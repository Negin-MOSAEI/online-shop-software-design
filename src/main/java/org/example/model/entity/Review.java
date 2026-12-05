package org.example.model.entity;

import org.example.model.exception.ValidationException;
import org.example.model.vo.ReviewContent;

import java.time.LocalDateTime;

public class Review {

    private final String id;
    private final String userId;
    private final String productId;
    private final ReviewContent content;
    private final LocalDateTime createdAt;

    public Review(
            String id,
            String userId,
            String productId,
            ReviewContent content) {

        this(id, userId, productId, content, LocalDateTime.now());
    }

    public Review(
            String id,
            String userId,
            String productId,
            ReviewContent content,
            LocalDateTime createdAt) {

        if (id == null || id.isBlank()
                || userId == null || userId.isBlank()
                || productId == null || productId.isBlank()) {
            throw new ValidationException("IDs cannot be empty.");
        }

        if (content == null) {
            throw new ValidationException("Content cannot be null.");
        }

        if (createdAt == null) {
            throw new ValidationException("Creation time cannot be null.");
        }

        this.id = id.trim();
        this.userId = userId.trim();
        this.productId = productId.trim();
        this.content = content;
        this.createdAt = createdAt;
    }

    public String getId() {
        return id;
    }

    public String getUserId() {
        return userId;
    }

    public String getProductId() {
        return productId;
    }

    public ReviewContent getContent() {
        return content;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
