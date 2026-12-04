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
import org.example.repository.CheckoutRepository;
import org.example.repository.OrderRepository;
import org.example.repository.PaymentRepository;
import org.example.repository.PaymentConfirmationRepository;

import java.util.ArrayList;
import java.util.List;

public class OrderService {

    private final UserService userService;
    private final CartService cartService;
    private final CatalogService catalogService;
    private final CheckoutRepository checkoutRepository;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentConfirmationRepository paymentConfirmationRepository;
    private final org.example.service.port.IdGenerator idGenerator;

    public OrderService(
            UserService userService,
            CartService cartService,
            CatalogService catalogService,
            CheckoutRepository checkoutRepository,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            PaymentConfirmationRepository paymentConfirmationRepository,
            org.example.service.port.IdGenerator idGenerator
    ) {
        if (userService == null
                || cartService == null
                || catalogService == null
                || checkoutRepository == null
                || orderRepository == null
                || paymentRepository == null
                || paymentConfirmationRepository == null
                || idGenerator == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.userService = userService;
        this.cartService = cartService;
        this.catalogService = catalogService;
        this.checkoutRepository = checkoutRepository;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.paymentConfirmationRepository = paymentConfirmationRepository;
        this.idGenerator = idGenerator;
    }

    // US 20 & US 22: Start checkout and calculate final amount by system
    public Money startCheckout() {
        userService.getCurrentUser();

        if (cartService.isCartEmpty()) {
            throw new DomainException("Cannot checkout with empty cart.");
        }

        for (CartItem item : cartService.getCartItems()) {
            Product product = catalogService.getProductById(item.getProductId());

            if (product.getStockQuantity() < item.getQuantity()) {
                throw new DomainException(
                        "Insufficient stock for product: " + product.getName());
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

        checkoutRepository.completeCheckout(
                user.getId(),
                cartItems,
                order,
                payment
        );

        return order;
    }

    // US 23 & US 25: Pay order and verify gateway result
    public Payment payOrder(String orderId) {
        Order order = getUserOrderDetails(orderId);

        if (order.isPaid()) {
            throw new DomainException("Order is already paid.");
        }

        if (!order.isPayable()) {
            throw new DomainException(
                    "Order is not payable in its current status: "
                            + order.getStatus());
        }

        String gatewayTxId =
                "TX-" + idGenerator.generate()
                        .substring(0, 8).toUpperCase();

        return verifyPayment(
                order.getId(),
                gatewayTxId,
                order.getTotalAmount()
        );
    }

    // US 24: Failed payment handling (order remains unpaid and retryable)
    public Payment recordFailedPayment(String orderId) {
        Order order = getUserOrderDetails(orderId);

        if (order.isPaid()) {
            throw new DomainException("Order is already paid.");
        }

        Payment payment = getPaymentByOrderId(order.getId());

        payment.markFailed();
        paymentRepository.update(payment);

        return payment;
    }

    // US 25: Payment verification by system from payment gateway
    public Payment verifyPayment(
            String orderId,
            String transactionId,
            Money paidAmount
    ) {
        Order order = getUserOrderDetails(orderId);

        if (order.isPaid()) {
            throw new DomainException("Order has already been paid.");
        }

        if (!order.isPayable()) {
            throw new DomainException(
                    "Order is not payable in its current status: "
                            + order.getStatus());
        }

        Payment payment = getPaymentByOrderId(order.getId());

        PaymentTransaction transaction =
                new PaymentTransaction(transactionId, paidAmount);

        try {
            payment.verifyTransaction(transaction);
        } catch (DomainException exception) {
            if (payment.getStatus() == PaymentStatus.FAILED) {
                paymentRepository.update(payment);
            }

            throw exception;
        }

        order.markPaid();

        paymentConfirmationRepository.confirmPayment(payment, order);

        return payment;
    }

    // US 26: View customer's previous orders
    public List<Order> getUserOrders() {
        User user = userService.getCurrentUser();

        return orderRepository.findByUserId(user.getId());
    }

    // US 27: View specific order details belonging to customer
    public Order getUserOrderDetails(String orderId) {
        User user = userService.getCurrentUser();
        Order order = getOrderByIdInternal(orderId);

        if (!order.getUserId().equals(user.getId())) {
            throw new DomainException(
                    "Access denied. This order does not belong to you.");
        }

        return order;
    }

    public Payment getPaymentByOrderId(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }

        return paymentRepository.findByOrderId(orderId.trim())
                .orElseThrow(() -> new DomainException(
                        "Payment record not found for order: " + orderId));
    }

    // Helper for US 30 & US 31: Check if user has purchased and paid for a product
    public boolean hasUserPurchasedProduct(String userId, String productId) {
        return orderRepository.hasUserPurchasedProduct(userId, productId);
    }

    // US 36: Admin order management and filtering by status
    public List<Order> getAllOrdersForAdmin(OrderStatus statusFilter) {
        User admin = userService.requireAdmin();

        if (admin.getRole() != UserRole.ADMIN) {
            throw new DomainException("Only admin can view all orders.");
        }

        return orderRepository.findAll().stream()
                .filter(order ->
                        statusFilter == null
                                || order.getStatus() == statusFilter)
                .toList();
    }

    public void updateOrderStatusByAdmin(
            String orderId,
            OrderStatus newStatus
    ) {
        userService.requireAdmin();

        Order order = getOrderByIdInternal(orderId);
        order.updateStatus(newStatus);

        orderRepository.update(order);
    }

    private Order getOrderByIdInternal(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }

        return orderRepository.findById(orderId.trim())
                .orElseThrow(() -> new DomainException(
                        "Order not found: " + orderId));
    }
}


