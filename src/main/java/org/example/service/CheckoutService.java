package org.example.service;

import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.entity.Product;
import org.example.model.entity.User;
import org.example.model.exception.DomainException;
import org.example.model.vo.Address;
import org.example.model.vo.CartItem;
import org.example.model.vo.Money;
import org.example.model.vo.OrderItem;
import org.example.model.vo.ShippingAddress;
import org.example.repository.CheckoutRepository;
import org.example.service.port.IdGenerator;

import java.util.ArrayList;
import java.util.List;

public class CheckoutService {

    private final UserService userService;
    private final CartService cartService;
    private final CatalogService catalogService;
    private final CheckoutRepository checkoutRepository;
    private final IdGenerator idGenerator;

    public CheckoutService(
            UserService userService,
            CartService cartService,
            CatalogService catalogService,
            CheckoutRepository checkoutRepository,
            IdGenerator idGenerator
    ) {
        if (userService == null
                || cartService == null
                || catalogService == null
                || checkoutRepository == null
                || idGenerator == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.userService = userService;
        this.cartService = cartService;
        this.catalogService = catalogService;
        this.checkoutRepository = checkoutRepository;
        this.idGenerator = idGenerator;
    }

    // US 20 & US 22
    public Money startCheckout() {
        userService.getCurrentUser();

        if (cartService.isCartEmpty()) {
            throw new DomainException("Cannot checkout with empty cart.");
        }

        for (CartItem item : cartService.getCartItems()) {
            Product product =
                    catalogService.getProductById(item.getProductId());

            if (product.getStockQuantity() < item.getQuantity()) {
                throw new DomainException(
                        "Insufficient stock for product: " + product.getName());
            }
        }

        return cartService.calculateCartTotal();
    }

    // US 20, US 21, US 22
    public Order placeOrder(String addressId) {
        User user = userService.getCurrentUser();

        if (cartService.isCartEmpty()) {
            throw new DomainException("Cannot place order with an empty cart.");
        }

        Address selectedAddress =
                (addressId == null || addressId.isBlank())
                        ? user.getDefaultAddress()
                        : user.getAddress(addressId);

        if (selectedAddress == null) {
            throw new DomainException(
                    "Please select or add a valid shipping address.");
        }

        List<CartItem> cartItems = cartService.getCartItems();
        List<OrderItem> orderItems = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            Product product =
                    catalogService.getProductById(cartItem.getProductId());

            if (!product.isActive()) {
                throw new DomainException(
                        "Product is no longer active: " + product.getName());
            }

            if (product.getStockQuantity() < cartItem.getQuantity()) {
                throw new DomainException(
                        "Insufficient stock for product: " + product.getName());
            }

            orderItems.add(new OrderItem(
                    product.getId(),
                    product.getName(),
                    product.getPrice(),
                    cartItem.getQuantity()
            ));
        }

        String orderId = idGenerator.generate();

        Order order = new Order(
                orderId,
                user.getId(),
                orderItems,
                new ShippingAddress(selectedAddress)
        );

        Payment payment = new Payment(
                idGenerator.generate(),
                order.getId(),
                order.getTotalAmount()
        );

        // Checkout persistence and stock deduction remain atomic.
        checkoutRepository.completeCheckout(
                user.getId(),
                cartItems,
                order,
                payment
        );

        return order;
    }
}