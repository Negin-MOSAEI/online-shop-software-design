package org.example.service;

import org.example.infrastructure.payment.SimulatedPaymentGateway;
import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.entity.User;
import org.example.model.enums.OrderStatus;
import org.example.model.exception.DomainException;
import org.example.model.exception.UnauthorizedException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;
import org.example.repository.CheckoutRepository;
import org.example.repository.OrderRepository;
import org.example.repository.PaymentConfirmationRepository;
import org.example.repository.PaymentRepository;
import org.example.service.port.IdGenerator;
import org.example.service.port.PaymentGateway;

import java.util.List;

public class OrderService {

    private final UserService userService;
    private final OrderRepository orderRepository;
    private final CheckoutService checkoutService;
    private final PaymentService paymentService;
    private final OrderAdminService orderAdminService;

    // Compatibility constructor for existing callers and tests.
    public OrderService(
            UserService userService,
            CartService cartService,
            CatalogService catalogService,
            CheckoutRepository checkoutRepository,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            PaymentConfirmationRepository paymentConfirmationRepository,
            IdGenerator idGenerator
    ) {
        this(
                userService,
                cartService,
                catalogService,
                checkoutRepository,
                orderRepository,
                paymentRepository,
                paymentConfirmationRepository,
                idGenerator,
                new SimulatedPaymentGateway(idGenerator),
                null
        );
    }

    // Compatibility overload for callers that inject a payment gateway.
    public OrderService(
            UserService userService,
            CartService cartService,
            CatalogService catalogService,
            CheckoutRepository checkoutRepository,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            PaymentConfirmationRepository paymentConfirmationRepository,
            IdGenerator idGenerator,
            PaymentGateway paymentGateway
    ) {
        this(
                userService,
                cartService,
                catalogService,
                checkoutRepository,
                orderRepository,
                paymentRepository,
                paymentConfirmationRepository,
                idGenerator,
                paymentGateway,
                null
        );
    }

    // Preferred constructor: infrastructure dependencies are injected.
    public OrderService(
            UserService userService,
            CartService cartService,
            CatalogService catalogService,
            CheckoutRepository checkoutRepository,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            PaymentConfirmationRepository paymentConfirmationRepository,
            IdGenerator idGenerator,
            PaymentGateway paymentGateway,
            org.example.repository.CancellationRepository cancellationRepository
    ) {
        if (userService == null
                || orderRepository == null
                || idGenerator == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.userService = userService;
        this.orderRepository = orderRepository;

        this.checkoutService = new CheckoutService(
                userService,
                cartService,
                catalogService,
                checkoutRepository,
                idGenerator
        );

        this.paymentService = new PaymentService(
                userService,
                orderRepository,
                paymentRepository,
                paymentConfirmationRepository,
                paymentGateway
        );

        OrderCancellationService cancellationService =
                cancellationRepository == null
                        ? null
                        : new OrderCancellationService(
                                userService,
                                cancellationRepository,
                                idGenerator
                        );

        this.orderAdminService = new OrderAdminService(
                userService,
                orderRepository,
                cancellationService
        );
    }
    public Money startCheckout() {
        return checkoutService.startCheckout();
    }

    public Order placeOrder(String addressId) {
        return checkoutService.placeOrder(addressId);
    }

    public Payment payOrder(String orderId) {
        return paymentService.payOrder(orderId);
    }

    public Payment recordFailedPayment(String orderId) {
        return paymentService.recordFailedPayment(orderId);
    }

    public Payment verifyPayment(
            String orderId,
            String transactionId,
            Money paidAmount
    ) {
        return paymentService.verifyPayment(
                orderId,
                transactionId,
                paidAmount
        );
    }

    public Payment getPaymentByOrderId(String orderId) {
        return paymentService.getPaymentByOrderId(orderId);
    }

    // US 26
    public List<Order> getUserOrders() {
        User user = userService.getCurrentUser();
        return orderRepository.findByUserId(user.getId());
    }

    // US 27
    public Order getUserOrderDetails(String orderId) {
        User user = userService.getCurrentUser();

        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }

        Order order = orderRepository.findById(orderId.trim())
                .orElseThrow(() -> new DomainException(
                        "Order not found: " + orderId));

        if (!order.getUserId().equals(user.getId())) {
            throw new UnauthorizedException(
                    "Access denied. This order does not belong to you.");
        }

        return order;
    }

    // Used by review-related business rules.
    public boolean hasUserPurchasedProduct(String userId, String productId) {
        return orderRepository.hasUserPurchasedProduct(userId, productId);
    }

    public List<Order> getAllOrdersForAdmin(OrderStatus statusFilter) {
        return orderAdminService.getAllOrdersForAdmin(statusFilter);
    }

    public void updateOrderStatusByAdmin(
            String orderId,
            OrderStatus newStatus
    ) {
        orderAdminService.updateOrderStatusByAdmin(orderId, newStatus);
    }
}
