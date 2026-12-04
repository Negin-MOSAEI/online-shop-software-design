package org.example.service.port;

import org.example.model.vo.Money;
import org.example.model.vo.PaymentTransaction;

public interface PaymentGateway {

    PaymentTransaction initiatePayment(Money amount);
}