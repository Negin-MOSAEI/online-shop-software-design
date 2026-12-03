package org.example.model.vo;

import org.example.model.exception.ValidationException;

public final class CartItem {

    private final String productId;
    private final int quantity;

    public CartItem(String productId, int quantity) {
        if (productId == null || productId.isBlank()) {
            throw new ValidationException("Product ID cannot be empty.");
        }
        if (quantity <= 0) {
            throw new ValidationException("Quantity must be positive.");
        }
        this.productId = productId.trim();
        this.quantity = quantity;
    }

    public CartItem withQuantity(int updatedQuantity) {
        return new CartItem(productId, updatedQuantity);
    }

    public String getProductId() { return productId; }
    public int getQuantity() { return quantity; }
}
