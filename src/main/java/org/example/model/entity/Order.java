package org.example.model.entity;

import org.example.model.enums.OrderStatus;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;
import org.example.model.vo.OrderItem;
import org.example.model.vo.ShippingAddress;

import java.time.LocalDateTime;
import java.util.List;

public class Order {

    private final String id;
    private final String userId;
    private final LocalDateTime createdAt;
    private final List<OrderItem> items;
    private final ShippingAddress shippingAddress;
    private final Money totalAmount;
    private OrderStatus status;

    public Order(String id, String userId, List<OrderItem> items,
                 ShippingAddress shippingAddress) {

        this(id, userId, items, shippingAddress,
                LocalDateTime.now(), OrderStatus.PENDING);
    }

    // Used when restoring an order from persistent storage.
    public Order(String id, String userId, List<OrderItem> items,
                 ShippingAddress shippingAddress,
                 LocalDateTime createdAt, OrderStatus status) {

        if (id == null || id.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }
        if (userId == null || userId.isBlank()) {
            throw new ValidationException("User ID cannot be empty.");
        }
        if (items == null || items.isEmpty()) {
            throw new ValidationException("Order must have items.");
        }
        if (shippingAddress == null) {
            throw new ValidationException("Shipping address required.");
        }
        if (createdAt == null) {
            throw new ValidationException("Order creation date cannot be null.");
        }
        if (status == null) {
            throw new ValidationException("Order status cannot be null.");
        }

        this.id = id.trim();
        this.userId = userId.trim();
        this.items = List.copyOf(items);
        this.shippingAddress = shippingAddress;
        this.createdAt = createdAt;
        this.status = status;

        Money total = Money.zero();

        for (OrderItem item : this.items) {
            total = total.add(item.getSubtotal());
        }

        this.totalAmount = total;
    }

    public void markPaid() {
        if (isPaid()) {
            throw new DomainException("Order is already paid.");
        }
        if (status == OrderStatus.CANCELLED) {
            throw new DomainException("Cancelled order cannot be paid.");
        }
        this.status = OrderStatus.CONFIRMED;
    }

    public void updateStatus(OrderStatus newStatus) {
        if (newStatus == null) {
            throw new ValidationException("Order status cannot be null.");
        }

        if (this.status == newStatus) {
            return;
        }

        boolean allowed = switch (this.status) {
            case PENDING -> newStatus == OrderStatus.CANCELLED;
            case CONFIRMED ->
                    newStatus == OrderStatus.PROCESSING
                            || newStatus == OrderStatus.CANCELLED;
            case PROCESSING -> newStatus == OrderStatus.SHIPPED;
            case SHIPPED -> newStatus == OrderStatus.DELIVERED;
            case DELIVERED, CANCELLED -> false;
        };

        if (!allowed) {
            throw new DomainException(
                    "Invalid order status transition: "
                            + this.status + " -> " + newStatus);
        }

        this.status = newStatus;
    }

    public boolean isPaid() {
        return status == OrderStatus.CONFIRMED
                || status == OrderStatus.PROCESSING
                || status == OrderStatus.SHIPPED
                || status == OrderStatus.DELIVERED;
    }

    public boolean isPayable() {
        return status == OrderStatus.PENDING;
    }

    public boolean containsProduct(String productId) {
        if (productId == null) {
            return false;
        }

        for (OrderItem item : items) {
            if (item.getProductId().equals(productId.trim())) {
                return true;
            }
        }

        return false;
    }

    public String getId() { return id; }
    public String getUserId() { return userId; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public List<OrderItem> getItems() { return items; }
    public ShippingAddress getShippingAddress() { return shippingAddress; }
    public Money getTotalAmount() { return totalAmount; }
    public OrderStatus getStatus() { return status; }
}

