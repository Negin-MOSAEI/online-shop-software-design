package org.example.repository;

import org.example.model.entity.Payment;

import java.util.Optional;

public interface PaymentRepository {

    void save(Payment payment);

    Optional<Payment> findByOrderId(String orderId);

    void update(Payment payment);
}
