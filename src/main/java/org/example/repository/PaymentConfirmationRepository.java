package org.example.repository;

import org.example.model.entity.Order;
import org.example.model.entity.Payment;

public interface PaymentConfirmationRepository {

    void confirmPayment(Payment payment, Order order);
}
