package org.example.model.entity;

import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.CartItem;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class Cart {

    private final String id;
    private final String userId;
    private final Map<String, CartItem> items = new LinkedHashMap<>();

    public Cart(String id, String userId) {
        if (id == null || id.isBlank() || userId == null || userId.isBlank()) {
            throw new ValidationException("IDs cannot be empty.");
        }
        this.id = id.trim();
        this.userId = userId.trim();
    }

    public void addItem(CartItem item) {
        if (item == null) {
            throw new ValidationException("Item cannot be null.");
        }
        CartItem existing = items.get(item.getProductId());
        if (existing == null) {
            items.put(item.getProductId(), item);
            return;
        }
        long updated = (long) existing.getQuantity() + item.getQuantity();
        if (updated > Integer.MAX_VALUE) {
            throw new DomainException("Cart quantity exceeds limit.");
        }
        items.put(item.getProductId(), existing.withQuantity((int) updated));
    }

    public void updateItemQuantity(String productId, int quantity) {
        if (productId == null || productId.isBlank()) {
            throw new ValidationException("Product ID cannot be empty.");
        }
        if (quantity <= 0) {
            throw new ValidationException("Quantity must be positive.");
        }
        CartItem existing = items.get(productId.trim());
        if (existing == null) {
            throw new DomainException("Product not in cart.");
        }
        items.put(productId.trim(), existing.withQuantity(quantity));
    }

    public void removeItem(String productId) {
        if (productId == null || productId.isBlank()) {
            throw new ValidationException("Product ID cannot be empty.");
        }
        if (items.remove(productId.trim()) == null) {
            throw new DomainException("Product not in cart.");
        }
    }

    public void clear() {
        items.clear();
    }

    public List<CartItem> getItems() {
        return List.copyOf(items.values());
    }

    public boolean containsProduct(String productId) {
        return productId != null && items.containsKey(productId.trim());
    }

    public int getItemCount() { return items.size(); }

    public long getTotalQuantity() {
        long total = 0;
        for (CartItem item : items.values()) {
            total += item.getQuantity();
        }
        return total;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public boolean isEmpty() { return items.isEmpty(); }
}
