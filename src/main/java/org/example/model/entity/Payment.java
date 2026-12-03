package org.example.model.entity;

import org.example.model.enums.PaymentStatus;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;
import org.example.model.vo.PaymentTransaction;
import java.util.ArrayList;
import java.util.List;

public class Payment {

    private final String id;
    private final String orderId;
    private final Money amount;
    private final List<PaymentTransaction> transactions = new ArrayList<>();
    private PaymentStatus status = PaymentStatus.PENDING;

    public Payment(String id, String orderId, Money amount) {
        if (id == null || id.isBlank() || orderId == null || orderId.isBlank()) {
            throw new ValidationException("IDs cannot be empty.");
        }
        if (amount == null) {
            throw new ValidationException("Amount cannot be null.");
        }
        this.id = id.trim();
        this.orderId = orderId.trim();
        this.amount = amount;
    }

    public void addTransaction(PaymentTransaction transaction) {
        if (transaction == null) {
            throw new ValidationException("Transaction cannot be null.");
        }
        transactions.add(transaction);
    }

    public void updateStatus(PaymentStatus status) {
        if (status == null) {
            throw new ValidationException("Status cannot be null.");
        }
        this.status = status;
    }

    public void markFailed() {
        if (this.status == PaymentStatus.SUCCESSFUL) {
            throw new DomainException("Successful payment cannot be marked as failed.");
        }
        this.status = PaymentStatus.FAILED;
    }

    public void verifyTransaction(PaymentTransaction transaction) {
        if (transaction == null) {
            throw new ValidationException("Transaction cannot be null.");
        }
        if (this.status == PaymentStatus.SUCCESSFUL) {
            throw new DomainException("Payment has already been verified and completed.");
        }
        if (!this.amount.equals(transaction.getAmount())) {
            this.status = PaymentStatus.FAILED;
            throw new DomainException("Paid amount does not match the order total amount.");
        }
        for (PaymentTransaction existing : transactions) {
            if (existing.getTransactionId().equals(transaction.getTransactionId())) {
                throw new DomainException("Duplicate payment transaction ID.");
            }
        }
        transactions.add(transaction);
        this.status = PaymentStatus.SUCCESSFUL;
    }

    public String getId() { return id; }
    public String getOrderId() { return orderId; }
    public Money getAmount() { return amount; }
    public List<PaymentTransaction> getTransactions() { return List.copyOf(transactions); }
    public PaymentStatus getStatus() { return status; }
}
