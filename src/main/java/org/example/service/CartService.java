package org.example.service;

import org.example.model.entity.Cart;
import org.example.model.entity.Product;
import org.example.model.exception.DomainException;
import org.example.model.vo.CartItem;
import org.example.model.vo.Money;
import org.example.repository.CartRepository;

import java.util.List;

public class CartService {

    private final CartRepository cartRepository;
    private final UserService userService;
    private final CatalogService catalogService;
    private final org.example.service.port.IdGenerator idGenerator;

    public CartService(
            UserService userService,
            CatalogService catalogService,
            CartRepository cartRepository,
            org.example.service.port.IdGenerator idGenerator) {

        if (userService == null
                || catalogService == null
                || cartRepository == null
                || idGenerator == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.userService = userService;
        this.catalogService = catalogService;
        this.cartRepository = cartRepository;
        this.idGenerator = idGenerator;
    }

    public void addProduct(String productId, int quantity) {
        if (quantity <= 0) {
            throw new DomainException("Quantity must be positive.");
        }

        String userId = userService.getCurrentUser().getId();
        Product product = catalogService.getProductById(productId);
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
            throw new DomainException(
                    "Insufficient stock for: " + product.getName()
            );
        }

        cart.addItem(new CartItem(productId, quantity));
        cartRepository.save(cart);
    }

    public List<CartItem> getCartItems() {
        return getOrCreateCart(
                userService.getCurrentUser().getId()
        ).getItems();
    }

    public void updateProductQuantity(String productId, int quantity) {
        String userId = userService.getCurrentUser().getId();
        Product product = catalogService.getProductById(productId);

        if (quantity <= 0) {
            throw new DomainException("Quantity must be positive.");
        }

        if (quantity > product.getStockQuantity()) {
            throw new DomainException("Insufficient stock.");
        }

        Cart cart = getOrCreateCart(userId);
        cart.updateItemQuantity(productId, quantity);
        cartRepository.save(cart);
    }

    public void removeProduct(String productId) {
        Cart cart = getOrCreateCart(
                userService.getCurrentUser().getId()
        );

        cart.removeItem(productId);
        cartRepository.save(cart);
    }

    public void clearCart() {
        Cart cart = getOrCreateCart(
                userService.getCurrentUser().getId()
        );

        cart.clear();
        cartRepository.save(cart);
    }

    public Money calculateCartTotal() {
        Money total = Money.zero();

        for (CartItem item : getCartItems()) {
            total = total.add(
                    catalogService.getProductById(item.getProductId())
                            .getPrice()
                            .multiply(item.getQuantity())
            );
        }

        return total;
    }

    public int getCartItemCount() {
        return getOrCreateCart(
                userService.getCurrentUser().getId()
        ).getItemCount();
    }

    public long getTotalQuantity() {
        return getOrCreateCart(
                userService.getCurrentUser().getId()
        ).getTotalQuantity();
    }

    public boolean isCartEmpty() {
        return getOrCreateCart(
                userService.getCurrentUser().getId()
        ).isEmpty();
    }

    private Cart getOrCreateCart(String userId) {
        return cartRepository.findByUserId(userId)
                .orElseGet(() -> {
                    Cart cart = new Cart(
                            idGenerator.generate(),
                            userId
                    );

                    cartRepository.save(cart);
                    return cart;
                });
    }
}
