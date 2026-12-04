package org.example.service;

import org.example.model.entity.Order;
import org.example.model.enums.OrderStatus;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.repository.OrderRepository;

import java.util.List;

public class OrderAdminService {

    private final UserService userService;
    private final OrderRepository orderRepository;
    private final OrderCancellationService cancellationService;

    public OrderAdminService(
            UserService userService,
            OrderRepository orderRepository
    ) {
        this(userService, orderRepository, null);
    }

    public OrderAdminService(
            UserService userService,
            OrderRepository orderRepository,
            OrderCancellationService cancellationService
    ) {
        if (userService == null || orderRepository == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.userService = userService;
        this.orderRepository = orderRepository;
        this.cancellationService = cancellationService;
    }

    // US 36
    public List<Order> getAllOrdersForAdmin(OrderStatus statusFilter) {
        userService.requireAdmin();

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

        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }
        if (newStatus == null) {
            throw new ValidationException("Order status cannot be null.");
        }

        if (newStatus == OrderStatus.CANCELLED) {
            if (cancellationService == null) {
                throw new DomainException(
                        "Order cancellation is not configured.");
            }
            cancellationService.cancelOrder(orderId);
            return;
        }

        Order order = orderRepository.findById(orderId.trim())
                .orElseThrow(() -> new DomainException(
                        "Order not found: " + orderId));

        order.updateStatus(newStatus);
        orderRepository.update(order);
    }
}
