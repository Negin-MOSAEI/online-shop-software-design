package org.example.service;

import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.entity.Product;
import org.example.model.entity.User;
import org.example.model.enums.OrderStatus;
import org.example.model.enums.PaymentStatus;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Address;
import org.example.model.vo.CartItem;
import org.example.model.vo.Money;
import org.example.model.vo.OrderItem;
import org.example.model.vo.PaymentTransaction;
import org.example.model.vo.ShippingAddress;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public class OrderService {

    private final Map<String, Order> ordersById = new LinkedHashMap<>();
    private final Map<String, Payment> paymentsByOrderId = new LinkedHashMap<>();
    private final UserService userService;
    private final CartService cartService;
    private final ProductService productService;

    public OrderService(UserService userService, CartService cartService, ProductService productService) {
        if (userService == null || cartService == null || productService == null) {
            throw new DomainException("Services cannot be null.");
        }
        this.userService = userService;
        this.cartService = cartService;
        this.productService = productService;
    }

    public OrderService(UserService userService, CartService cartService) {
        if (userService == null || cartService == null) {
            throw new DomainException("Services cannot be null.");
        }
        this.userService = userService;
        this.cartService = cartService;
        this.productService = null;
    }

    // US 20 & US 22: Start checkout and calculate final amount by system
    public Money startCheckout() {
        userService.getCurrentUser();
        if (cartService.isCartEmpty()) {
            throw new DomainException("Cannot checkout with empty cart.");
        }
        if (productService != null) {
            for (CartItem item : cartService.getCartItems()) {
                Product product = productService.getProductById(item.getProductId());
                if (product.getStockQuantity() < item.getQuantity()) {
                    throw new DomainException("Insufficient stock for product: " + product.getName());
                }
            }
        }
        return cartService.calculateCartTotal();
    }

    // US 20, US 21, US 22: Select shipping address and place order
    public Order placeOrder(String addressId) {
        User user = userService.getCurrentUser();
        if (cartService.isCartEmpty()) {
            throw new DomainException("Cannot place order with an empty cart.");
        }
        Address selectedAddress = (addressId == null || addressId.isBlank())
                ? user.getDefaultAddress()
                : user.getAddress(addressId);
        if (selectedAddress == null) {
            throw new DomainException("Please select or add a valid shipping address.");
        }

        List<CartItem> cartItems = cartService.getCartItems();
        List<OrderItem> orderItems = new ArrayList<>();

        for (CartItem cartItem : cartItems) {
            Product product = requireProductService().getProductById(cartItem.getProductId());
            if (!product.isActive()) {
                throw new DomainException("Product is no longer active: " + product.getName());
            }
            if (product.getStockQuantity() < cartItem.getQuantity()) {
                throw new DomainException("Insufficient stock for product: " + product.getName());
            }
            orderItems.add(new OrderItem(
                    product.getId(),
                    product.getName(),
                    product.getPrice(),
                    cartItem.getQuantity()));
        }

        for (CartItem cartItem : cartItems) {
            Product product = requireProductService().getProductById(cartItem.getProductId());
            product.changeStock(-cartItem.getQuantity());
        }

        String orderId = "ORD-" + (ordersById.size() + 1001);
        Order order = new Order(orderId, user.getId(), orderItems, new ShippingAddress(selectedAddress));
        Payment payment = new Payment("PAY-" + (paymentsByOrderId.size() + 1001),
                order.getId(), order.getTotalAmount());

        ordersById.put(order.getId(), order);
        paymentsByOrderId.put(order.getId(), payment);
        cartService.clearCart();
        return order;
    }

    // US 23 & US 25: Pay order and verify gateway result
    public Payment payOrder(String orderId) {
        Order order = getUserOrderDetails(orderId);
        if (order.isPaid()) {
            throw new DomainException("Order is already paid.");
        }
        if (!order.isPayable()) {
            throw new DomainException("Order is not payable in its current status: " + order.getStatus());
        }
        String gatewayTxId = "TX-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        return verifyPayment(order.getId(), gatewayTxId, order.getTotalAmount());
    }

    // US 24: Failed payment handling (order remains unpaid and retryable)
    public Payment recordFailedPayment(String orderId) {
        Order order = getUserOrderDetails(orderId);
        if (order.isPaid()) {
            throw new DomainException("Order is already paid.");
        }
        Payment payment = getPaymentByOrderId(order.getId());
        payment.markFailed();
        return payment;
    }

    // US 25: Payment verification by system from payment gateway
    public Payment verifyPayment(String orderId, String transactionId, Money paidAmount) {
        Order order = getOrderByIdInternal(orderId);
        if (order.isPaid()) {
            throw new DomainException("Order has already been paid.");
        }
        Payment payment = getPaymentByOrderId(order.getId());
        PaymentTransaction tx = new PaymentTransaction(transactionId, paidAmount);
        payment.verifyTransaction(tx);
        order.markPaid();
        return payment;
    }

    // US 26: View customer's previous orders
    public List<Order> getUserOrders() {
        User user = userService.getCurrentUser();
        return ordersById.values().stream()
                .filter(o -> o.getUserId().equals(user.getId()))
                .toList();
    }

    // US 27: View specific order details belonging to customer
    public Order getUserOrderDetails(String orderId) {
        User user = userService.getCurrentUser();
        Order order = getOrderByIdInternal(orderId);
        if (!order.getUserId().equals(user.getId())) {
            throw new DomainException("Access denied. This order does not belong to you.");
        }
        return order;
    }

    public Payment getPaymentByOrderId(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }
        Payment payment = paymentsByOrderId.get(orderId.trim());
        if (payment == null) {
            throw new DomainException("Payment record not found for order: " + orderId);
        }
        return payment;
    }

    // Helper for US 30 & US 31: Check if user has purchased and paid for a product
    public boolean hasUserPurchasedProduct(String userId, String productId) {
        if (userId == null || productId == null) {
            return false;
        }
        return ordersById.values().stream()
                .filter(o -> o.getUserId().equals(userId.trim()))
                .filter(Order::isPaid)
                .anyMatch(o -> o.containsProduct(productId));
    }

    // US 36: Admin order management and filtering by status
    public List<Order> getAllOrdersForAdmin(OrderStatus statusFilter) {
        User admin = userService.requireAdmin();
        if (admin.getRole() != UserRole.ADMIN) {
            throw new DomainException("Only admin can view all orders.");
        }
        return ordersById.values().stream()
                .filter(o -> statusFilter == null || o.getStatus() == statusFilter)
                .toList();
    }

    public void updateOrderStatusByAdmin(String orderId, OrderStatus newStatus) {
        userService.requireAdmin();
        Order order = getOrderByIdInternal(orderId);
        order.updateStatus(newStatus);
    }

    private Order getOrderByIdInternal(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }
        Order order = ordersById.get(orderId.trim());
        if (order == null) {
            throw new DomainException("Order not found: " + orderId);
        }
        return order;
    }

    private ProductService requireProductService() {
        if (productService == null) {
            throw new DomainException("ProductService is not configured.");
        }
        return productService;
    }
}
