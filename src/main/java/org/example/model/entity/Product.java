package org.example.model.entity;

import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;

import java.time.LocalDateTime;

public class Product {

    private final String id;
    private final LocalDateTime createdAt;
    private String name;
    private String description;
    private String brand;
    private Money price;
    private String categoryId;
    private int stockQuantity;
    private boolean active;
    private double averageRating;
    private int reviewCount;
    private long viewCount;

    public Product(String id, String name, String description, String brand,
                   Money price, String categoryId, int stockQuantity) {
        this(id, name, description, brand, price, categoryId,
                stockQuantity, true, LocalDateTime.now(), 0.0, 0, 0);
    }

    /*
     * Used when restoring a product from persistent storage.
     * All persisted state is restored without replacing it with defaults.
     */
    public Product(String id, String name, String description, String brand,
                   Money price, String categoryId, int stockQuantity,
                   boolean active, LocalDateTime createdAt,
                   double averageRating, int reviewCount, long viewCount) {

        if (id == null || id.isBlank()) {
            throw new ValidationException("Product ID cannot be empty.");
        }
        if (createdAt == null) {
            throw new ValidationException("Product creation date cannot be null.");
        }
        if (stockQuantity < 0) {
            throw new ValidationException("Stock cannot be negative.");
        }
        if (viewCount < 0) {
            throw new ValidationException("View count cannot be negative.");
        }

        this.id = id.trim();
        this.createdAt = createdAt;
        this.active = active;

        updateDetails(name, description, brand, price, categoryId);
        changeInitialStock(stockQuantity);
        updateRatingSummary(averageRating, reviewCount);
        this.viewCount = viewCount;
    }

    private void changeInitialStock(int stockQuantity) {
        this.stockQuantity = stockQuantity;
    }

    public void updateDetails(String name, String description, String brand,
                              Money price, String categoryId) {
        if (name == null || name.isBlank()) {
            throw new ValidationException("Name cannot be empty.");
        }
        if (description == null || description.isBlank()) {
            throw new ValidationException("Description cannot be empty.");
        }
        if (brand == null || brand.isBlank()) {
            throw new ValidationException("Brand cannot be empty.");
        }
        if (price == null) {
            throw new ValidationException("Price cannot be null.");
        }
        if (categoryId == null || categoryId.isBlank()) {
            throw new ValidationException("Category ID cannot be empty.");
        }

        this.name = name.trim();
        this.description = description.trim();
        this.brand = brand.trim();
        this.price = price;
        this.categoryId = categoryId.trim();
    }

    public void changeStock(int delta) {
        if (delta == 0) {
            throw new ValidationException("Stock change cannot be zero.");
        }

        long updated = (long) stockQuantity + delta;

        if (updated < 0) {
            throw new DomainException("Insufficient stock.");
        }
        if (updated > Integer.MAX_VALUE) {
            throw new DomainException("Stock exceeds limit.");
        }

        stockQuantity = (int) updated;
    }

    public void updateRatingSummary(double average, int count) {
        if (!Double.isFinite(average) || average < 0 || average > 5) {
            throw new ValidationException("Rating must be 0 to 5.");
        }
        if (count < 0) {
            throw new ValidationException("Review count cannot be negative.");
        }

        this.averageRating = average;
        this.reviewCount = count;
    }

    public void recordView() {
        if (viewCount == Long.MAX_VALUE) {
            throw new DomainException("View count exceeds limit.");
        }
        viewCount++;
    }

    public void activate() {
        active = true;
    }

    public void deactivate() {
        active = false;
    }

    public String getId() { return id; }
    public String getName() { return name; }
    public String getDescription() { return description; }
    public String getBrand() { return brand; }
    public Money getPrice() { return price; }
    public String getCategoryId() { return categoryId; }
    public int getStockQuantity() { return stockQuantity; }
    public LocalDateTime getCreatedAt() { return createdAt; }
    public boolean isActive() { return active; }
    public double getAverageRating() { return averageRating; }
    public int getReviewCount() { return reviewCount; }
    public long getViewCount() { return viewCount; }
    public boolean isInStock() { return stockQuantity > 0; }
}
