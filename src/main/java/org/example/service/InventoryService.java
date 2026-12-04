package org.example.service;

import org.example.model.entity.Product;
import org.example.model.entity.User;

import org.example.model.exception.DomainException;
import org.example.model.exception.NotFoundException;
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
                .orElseThrow(() -> new NotFoundException("Product not found or inactive."));
        if (!product.isActive()) {
            throw new NotFoundException("Product not found or inactive.");
        }
        return product;
    }

    private Product getProductByIdIncludingInactive(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new DomainException("Product not found."));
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