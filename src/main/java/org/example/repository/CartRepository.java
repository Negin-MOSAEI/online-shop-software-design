package org.example.repository;

import org.example.model.entity.Cart;

import java.util.Optional;

public interface CartRepository {

    Optional<Cart> findByUserId(String userId);

    void save(Cart cart);
}
