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

    public OrderAdminService(
            UserService userService,
            OrderRepository orderRepository
    ) {
        if (userService == null || orderRepository == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.userService = userService;
        this.orderRepository = orderRepository;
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

        Order order = orderRepository.findById(orderId.trim())
                .orElseThrow(() -> new DomainException(
                        "Order not found: " + orderId));

        order.updateStatus(newStatus);
        orderRepository.update(order);
    }
}