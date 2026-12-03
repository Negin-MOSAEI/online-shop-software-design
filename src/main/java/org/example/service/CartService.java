package org.example.service;

import org.example.model.entity.Cart;
import org.example.model.entity.Product;
import org.example.model.exception.DomainException;
import org.example.model.vo.CartItem;
import org.example.model.vo.Money;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class CartService {

    private final Map<String, Cart> cartsByUserId = new HashMap<>();
    private final UserService userService;
    private final ProductService productService;

    public CartService(UserService userService, ProductService productService) {
        if (userService == null || productService == null) {
            throw new DomainException("Services cannot be null.");
        }
        this.userService = userService;
        this.productService = productService;
    }

    public void addProduct(String productId, int quantity) {
        if (quantity <= 0) {
            throw new DomainException("Quantity must be positive.");
        }
        String userId = userService.getCurrentUser().getId();
        Product product = productService.getProductById(productId);
        Cart cart = getOrCreateCart(userId);
        int existing = 0;
        for (CartItem item : cart.getItems()) {
            if (item.getProductId().equals(productId)) {
                existing = item.getQuantity();
                break;
            }
        }
        long requested = (long) existing + quantity;
        if (requested > product.getStockQuantity()) {
            throw new DomainException("Insufficient stock for: " + product.getName());
        }
        cart.addItem(new CartItem(productId, quantity));
    }

    public List<CartItem> getCartItems() {
        return getOrCreateCart(userService.getCurrentUser().getId()).getItems();
    }

    public void updateProductQuantity(String productId, int quantity) {
        String userId = userService.getCurrentUser().getId();
        Product product = productService.getProductById(productId);
        if (quantity <= 0) {
            throw new DomainException("Quantity must be positive.");
        }
        if (quantity > product.getStockQuantity()) {
            throw new DomainException("Insufficient stock.");
        }
        getOrCreateCart(userId).updateItemQuantity(productId, quantity);
    }

    public void removeProduct(String productId) {
        getOrCreateCart(userService.getCurrentUser().getId()).removeItem(productId);
    }

    public void clearCart() {
        getOrCreateCart(userService.getCurrentUser().getId()).clear();
    }

    public Money calculateCartTotal() {
        Money total = Money.zero();
        for (CartItem item : getCartItems()) {
            total = total.add(
                    productService.getProductById(item.getProductId())
                            .getPrice().multiply(item.getQuantity()));
        }
        return total;
    }

    public int getCartItemCount() {
        return getOrCreateCart(userService.getCurrentUser().getId()).getItemCount();
    }

    public long getTotalQuantity() {
        return getOrCreateCart(userService.getCurrentUser().getId()).getTotalQuantity();
    }

    public boolean isCartEmpty() {
        return getOrCreateCart(userService.getCurrentUser().getId()).isEmpty();
    }

    private Cart getOrCreateCart(String userId) {
        return cartsByUserId.computeIfAbsent(
                userId, id -> new Cart(UUID.randomUUID().toString(), id));
    }
}
