package org.example.infrastructure.payment;

import org.example.model.exception.DomainException;
import org.example.model.vo.Money;
import org.example.model.vo.PaymentTransaction;
import org.example.service.port.IdGenerator;
import org.example.service.port.PaymentGateway;

public class SimulatedPaymentGateway implements PaymentGateway {

    private final IdGenerator idGenerator;

    public SimulatedPaymentGateway(IdGenerator idGenerator) {
        if (idGenerator == null) {
            throw new DomainException("ID generator cannot be null.");
        }

        this.idGenerator = idGenerator;
    }

    @Override
    public PaymentTransaction initiatePayment(Money amount) {
        if (amount == null) {
            throw new DomainException("Payment amount cannot be null.");
        }

        String transactionId =
                "TX-" + idGenerator.generate()
                        .substring(0, 8)
                        .toUpperCase();

        return new PaymentTransaction(transactionId, amount);
    }
}