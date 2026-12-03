package org.example.repository;

import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.vo.CartItem;

import java.util.List;

/**
 * Coordinates all database changes required to complete a checkout.
 *
 * Implementations must execute the entire operation atomically:
 * - decrease product stock,
 * - record stock changes,
 * - save the order and its items,
 * - save the payment,
 * - clear the user's cart.
 */
public interface CheckoutRepository {

    void completeCheckout(
            String userId,
            List<CartItem> cartItems,
            Order order,
            Payment payment
    );
}
