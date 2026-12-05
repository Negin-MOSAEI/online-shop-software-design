package org.example.model.vo;

import org.example.model.exception.ValidationException;

import java.time.LocalDateTime;

public final class PaymentTransaction {

    private final String transactionId;
    private final Money amount;
    private final LocalDateTime createdAt;

    public PaymentTransaction(String transactionId, Money amount) {
        this(transactionId, amount, LocalDateTime.now());
    }

    // Used when restoring a transaction from persistent storage.
    public PaymentTransaction(
            String transactionId,
            Money amount,
            LocalDateTime createdAt) {

        if (transactionId == null || transactionId.isBlank()) {
            throw new ValidationException("Transaction ID cannot be empty.");
        }
        if (amount == null) {
            throw new ValidationException("Amount cannot be null.");
        }
        if (createdAt == null) {
            throw new ValidationException("Transaction date cannot be null.");
        }

        this.transactionId = transactionId.trim();
        this.amount = amount;
        this.createdAt = createdAt;
    }

    public String getTransactionId() { return transactionId; }
    public Money getAmount() { return amount; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}
