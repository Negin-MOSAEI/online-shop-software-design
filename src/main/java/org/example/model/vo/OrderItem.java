package org.example.model.vo;

import org.example.model.exception.ValidationException;

public final class OrderItem {

    private final String productId;
    private final String productName;
    private final Money unitPrice;
    private final int quantity;

    public OrderItem(String productId, String productName, Money unitPrice, int quantity) {
        if (productId == null || productId.isBlank()) {
            throw new ValidationException("Product ID cannot be empty.");
        }
        if (productName == null || productName.isBlank()) {
            throw new ValidationException("Product name cannot be empty.");
        }
        if (unitPrice == null) {
            throw new ValidationException("Unit price cannot be null.");
        }
        if (quantity <= 0) {
            throw new ValidationException("Quantity must be positive.");
        }
        this.productId = productId.trim();
        this.productName = productName.trim();
        this.unitPrice = unitPrice;
        this.quantity = quantity;
    }

    public String getProductId() { return productId; }
    public String getProductName() { return productName; }
    public Money getUnitPrice() { return unitPrice; }
    public int getQuantity() { return quantity; }

    public Money getSubtotal() {
        return unitPrice.multiply(quantity);
    }
}
