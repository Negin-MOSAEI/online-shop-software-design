package org.example.infrastructure.persistence.memory;

import org.example.model.entity.Cart;
import org.example.model.exception.ValidationException;
import org.example.model.vo.CartItem;
import org.example.repository.CartRepository;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryCartRepository implements CartRepository {

    private final Map<String, Cart> cartsByUserId = new HashMap<>();

    @Override
    public Optional<Cart> findByUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new ValidationException("User ID cannot be empty.");
        }

        Cart cart = cartsByUserId.get(userId.trim());

        if (cart == null) {
            return Optional.empty();
        }

        return Optional.of(copyOf(cart));
    }

    @Override
    public void save(Cart cart) {
        if (cart == null) {
            throw new ValidationException("Cart cannot be null.");
        }

        cartsByUserId.put(cart.getUserId(), copyOf(cart));
    }

    private Cart copyOf(Cart original) {
        Cart copy = new Cart(
                original.getId(),
                original.getUserId()
        );

        for (CartItem item : original.getItems()) {
            copy.addItem(item);
        }

        return copy;
    }
}
