package org.example.repository;

/**
 * Atomically cancels an order, restores its stock, and records a refund
 * when the associated payment was successful.
 */
public interface CancellationRepository {

    /**
     * @return true if the order was cancelled; false if it was already cancelled.
     */
    boolean cancelAndRestock(String orderId, String refundTransactionId);
}
