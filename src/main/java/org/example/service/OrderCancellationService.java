package org.example.service;

import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.repository.CancellationRepository;
import org.example.service.port.IdGenerator;

public class OrderCancellationService {

    private final UserService userService;
    private final CancellationRepository cancellationRepository;
    private final IdGenerator idGenerator;

    public OrderCancellationService(
            UserService userService,
            CancellationRepository cancellationRepository,
            IdGenerator idGenerator
    ) {
        if (userService == null
                || cancellationRepository == null
                || idGenerator == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.userService = userService;
        this.cancellationRepository = cancellationRepository;
        this.idGenerator = idGenerator;
    }

    public boolean cancelOrder(String orderId) {
        userService.requireAdmin();

        if (orderId == null || orderId.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }

        String refundTransactionId = "REFUND-" + idGenerator.generate();

        return cancellationRepository.cancelAndRestock(
                orderId.trim(),
                refundTransactionId
        );
    }
}
