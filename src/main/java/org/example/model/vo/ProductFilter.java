package org.example.model.vo;

import org.example.model.exception.ValidationException;

public final class ProductFilter {

    private final String categoryId;
    private final String keyword;
    private final String brand;
    private final Money minPrice;
    private final Money maxPrice;
    private final Double minRating;
    private final Double maxRating;
    private final Boolean inStockOnly;

    public ProductFilter(String categoryId, String keyword, String brand,
                         Money minPrice, Money maxPrice,
                         Double minRating, Double maxRating) {
        this(categoryId, keyword, brand, minPrice, maxPrice, minRating, maxRating, null);
    }

    public ProductFilter(String categoryId, String keyword, String brand,
                         Money minPrice, Money maxPrice,
                         Double minRating, Double maxRating,
                         Boolean inStockOnly) {
        this.categoryId = normalize(categoryId);
        this.keyword = normalize(keyword);
        this.brand = normalize(brand);

        if (minPrice != null && maxPrice != null && minPrice.compareTo(maxPrice) > 0) {
            throw new ValidationException("Min price exceeds max price.");
        }
        if (minRating != null && (minRating < 1 || minRating > 5)) {
            throw new ValidationException("Min rating must be between 1 and 5.");
        }
        if (maxRating != null && (maxRating < 1 || maxRating > 5)) {
            throw new ValidationException("Max rating must be between 1 and 5.");
        }
        if (minRating != null && maxRating != null && minRating > maxRating) {
            throw new ValidationException("Min rating exceeds max rating.");
        }

        this.minPrice = minPrice;
        this.maxPrice = maxPrice;
        this.minRating = minRating;
        this.maxRating = maxRating;
        this.inStockOnly = inStockOnly;
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public String getCategoryId() { return categoryId; }
    public String getKeyword() { return keyword; }
    public String getBrand() { return brand; }
    public Money getMinPrice() { return minPrice; }
    public Money getMaxPrice() { return maxPrice; }
    public Double getMinRating() { return minRating; }
    public Double getMaxRating() { return maxRating; }
    public Boolean getInStockOnly() { return inStockOnly; }
}
