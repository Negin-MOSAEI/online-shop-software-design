package org.example.service;

/**
 * Checks whether a user has purchased a specific product.
 */
@FunctionalInterface
public interface ProductPurchaseVerifier {

    boolean hasPurchased(String userId, String productId);
}
