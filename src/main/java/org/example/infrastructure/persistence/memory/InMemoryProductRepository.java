package org.example.infrastructure.persistence.memory;

import org.example.model.entity.Product;
import org.example.repository.ProductRepository;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class InMemoryProductRepository implements ProductRepository {

    private final Map<String, Product> products = new LinkedHashMap<>();

    @Override
    public void save(Product product) {
        if (products.containsKey(product.getId())) {
            throw new IllegalStateException("Product already exists.");
        }

        products.put(product.getId(), copy(product));
    }

    @Override
    public Optional<Product> findById(String id) {
        return Optional.ofNullable(products.get(id))
                .map(this::copy);
    }

    @Override
    public List<Product> findAll() {
        return products.values().stream()
                .map(this::copy)
                .toList();
    }

    @Override
    public void update(Product product) {
        Product current = products.get(product.getId());

        if (current == null) {
            throw new IllegalStateException("Product not found: " + product.getId());
        }

        Product updated = new Product(
                current.getId(),
                product.getName(),
                product.getDescription(),
                product.getBrand(),
                product.getPrice(),
                product.getCategoryId(),
                current.getStockQuantity(),
                product.isActive(),
                current.getCreatedAt(),
                current.getAverageRating(),
                current.getReviewCount(),
                current.getViewCount()
        );

        products.put(updated.getId(), updated);
    }

    @Override
    public void incrementViewCount(String id) {
        Product current = products.get(id);

        if (current == null) {
            throw new IllegalStateException("Product not found: " + id);
        }

        Product updated = copy(current);
        updated.recordView();
        products.put(id, updated);
    }

    private Product copy(Product product) {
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
}