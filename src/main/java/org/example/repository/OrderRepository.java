package org.example.repository;

import org.example.model.entity.Order;

import java.util.List;
import java.util.Optional;

public interface OrderRepository {

    void save(Order order);

    Optional<Order> findById(String id);

    List<Order> findByUserId(String userId);

    List<Order> findAll();

    void update(Order order);
    /**
     * Returns true when the user has at least one paid order containing the product.
     */
    default boolean hasUserPurchasedProduct(String userId, String productId) {
        if (userId == null || userId.isBlank()
                || productId == null || productId.isBlank()) {
            return false;
        }

        return findByUserId(userId.trim()).stream()
                .filter(org.example.model.entity.Order::isPaid)
                .anyMatch(order -> order.containsProduct(productId.trim()));
    }
}
