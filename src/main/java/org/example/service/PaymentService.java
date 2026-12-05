package org.example.service;

import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.entity.User;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;
import org.example.model.vo.PaymentTransaction;
import org.example.repository.OrderRepository;
import org.example.repository.PaymentConfirmationRepository;
import org.example.repository.PaymentRepository;
import org.example.service.port.PaymentGateway;

public class PaymentService {

    private final UserService userService;
    private final OrderRepository orderRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentConfirmationRepository paymentConfirmationRepository;
    private final PaymentGateway paymentGateway;

    public PaymentService(
            UserService userService,
            OrderRepository orderRepository,
            PaymentRepository paymentRepository,
            PaymentConfirmationRepository paymentConfirmationRepository,
            PaymentGateway paymentGateway
    ) {
        if (userService == null
                || orderRepository == null
                || paymentRepository == null
                || paymentConfirmationRepository == null
                || paymentGateway == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.userService = userService;
        this.orderRepository = orderRepository;
        this.paymentRepository = paymentRepository;
        this.paymentConfirmationRepository = paymentConfirmationRepository;
        this.paymentGateway = paymentGateway;
    }

    // US 23 & US 25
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

        PaymentTransaction transaction =
                paymentGateway.initiatePayment(order.getTotalAmount());

        return verifyPayment(
                order.getId(),
                transaction.getTransactionId(),
                transaction.getAmount()
        );
    }

    // US 24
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

    // US 25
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
            if (payment.getStatus()
                    == org.example.model.enums.PaymentStatus.FAILED) {
                paymentRepository.update(payment);
            }

            throw exception;
        }

        order.markPaid();

        // Successful payment and order confirmation remain atomic.
        paymentConfirmationRepository.confirmPayment(payment, order);

        return payment;
    }

    public Payment getPaymentByOrderId(String orderId) {
        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }

        return paymentRepository.findByOrderId(orderId.trim())
                .orElseThrow(() -> new DomainException(
                        "Payment record not found for order: " + orderId));
    }

    private Order getUserOrderDetails(String orderId) {
        User user = userService.getCurrentUser();

        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }

        Order order = orderRepository.findById(orderId.trim())
                .orElseThrow(() -> new DomainException(
                        "Order not found: " + orderId));

        if (!order.getUserId().equals(user.getId())) {
            throw new DomainException(
                    "Access denied. This order does not belong to you.");
        }

        return order;
    }
}