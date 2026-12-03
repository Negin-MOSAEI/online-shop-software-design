package org.example.model.vo;

import org.example.model.exception.ValidationException;

import java.time.LocalDateTime;

public final class StockChange {

    private final String productId;
    private final int quantityChange;
    private final String reason;
    private final LocalDateTime createdAt;

    public StockChange(String productId, int quantityChange, String reason) {
        this(productId, quantityChange, reason, LocalDateTime.now());
    }

    public StockChange(
            String productId,
            int quantityChange,
            String reason,
            LocalDateTime createdAt) {

        if (productId == null || productId.isBlank()) {
            throw new ValidationException("Product ID cannot be empty.");
        }
        if (quantityChange == 0) {
            throw new ValidationException("Change cannot be zero.");
        }
        if (reason == null || reason.isBlank()) {
            throw new ValidationException("Reason cannot be empty.");
        }
        if (createdAt == null) {
            throw new ValidationException("Creation time cannot be null.");
        }

        this.productId = productId.trim();
        this.quantityChange = quantityChange;
        this.reason = reason.trim();
        this.createdAt = createdAt;
    }

    public String getProductId() {
        return productId;
    }

    public int getQuantityChange() {
        return quantityChange;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }
}
