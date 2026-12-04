package org.example.service;

import org.example.model.entity.Product;
import org.example.model.entity.User;

import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.CartItem;
import org.example.model.vo.StockChange;
import org.example.repository.ProductRepository;
import org.example.repository.StockChangeRepository;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class InventoryService {
    private final ProductRepository productRepository;
    private final StockChangeRepository stockChangeRepository;
    private final AuthorizationPolicy authorizationPolicy;

    public InventoryService(
            ProductRepository productRepository,
            StockChangeRepository stockChangeRepository,
            AuthorizationPolicy authorizationPolicy
    ) {
        if (productRepository == null || stockChangeRepository == null
                || authorizationPolicy == null) {
            throw new DomainException("Dependencies cannot be null.");
        }
        this.productRepository = productRepository;
        this.stockChangeRepository = stockChangeRepository;
        this.authorizationPolicy = authorizationPolicy;
    }

    private Product getProductById(String id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new DomainException("Product not found or inactive."));
        if (!product.isActive()) {
            throw new DomainException("Product not found or inactive.");
        }
        return product;
    }

    private Product getProductByIdIncludingInactive(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new DomainException("Product not found."));
    }

public void decreaseStockForOrder(List<CartItem> cartItems) {
        if (cartItems == null || cartItems.isEmpty()) {
            throw new DomainException("Order items cannot be empty.");
        }

        Map<String, Long> quantitiesByProductId = new LinkedHashMap<>();

        for (CartItem item : cartItems) {
            if (item == null || item.getQuantity() <= 0) {
                throw new ValidationException("Invalid cart item quantity.");
            }

            quantitiesByProductId.merge(
                    item.getProductId(),
                    (long) item.getQuantity(),
                    Long::sum
            );
        }

        List<Product> updatedProducts = new ArrayList<>();

        for (Map.Entry<String, Long> entry : quantitiesByProductId.entrySet()) {
            Product product = getProductById(entry.getKey());
            long requestedQuantity = entry.getValue();

            if (requestedQuantity > Integer.MAX_VALUE) {
                throw new DomainException("Requested quantity exceeds limit.");
            }

            if (product.getStockQuantity() < requestedQuantity) {
                throw new DomainException(
                        "Insufficient stock for product: " + product.getName());
            }

            Product updatedProduct = copyProduct(product);
            updatedProduct.changeStock(-(int) requestedQuantity);
            updatedProducts.add(updatedProduct);
        }

        productRepository.updateAll(updatedProducts);
    }

public List<Product> viewInventory(User admin) {
        ensureAdmin(admin);
        return productRepository.findAll();
    }

public StockChange changeInventory(
            User admin, String productId, int delta, String reason) {

        ensureAdmin(admin);

        Product product = getProductByIdIncludingInactive(productId);

        // Validate the reason and delta before changing the product object.
        StockChange change = new StockChange(
                product.getId(), delta, reason);

        // Stock and its history are persisted together by the repository.
        stockChangeRepository.changeStock(product, change);

        return change;
    }

public List<StockChange> getStockHistory(User admin, String productId) {
        ensureAdmin(admin);
        Product product = getProductByIdIncludingInactive(productId);

        return stockChangeRepository.findByProductId(product.getId());
    }

private Product copyProduct(Product product) {
        return new Product(
                product.getId(),
                product.getName(),
                product.getDescription(),
                product.getBrand(),
                product.getPrice(),
                product.getCategoryId(),
                product.getStockQuantity(),
                product.isActive(),
                product.getCreatedAt(),
                product.getAverageRating(),
                product.getReviewCount(),
                product.getViewCount()
        );
    }

private void ensureAdmin(User user) {
        authorizationPolicy.requireAdmin(user);
    }
}