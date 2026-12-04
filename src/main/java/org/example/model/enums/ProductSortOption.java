package org.example.model.enums;

import org.example.model.entity.Product;

import java.util.Comparator;

public enum ProductSortOption {

    PRICE_ASC(
            1,
            "Cheapest (Price Ascending)",
            Comparator.comparing(Product::getPrice)
    ),

    PRICE_DESC(
            2,
            "Most Expensive (Price Descending)",
            Comparator.comparing(Product::getPrice).reversed()
    ),

    NEWEST(
            3,
            "Newest",
            Comparator.comparing(Product::getCreatedAt).reversed()
    ),

    MOST_POPULAR(
            4,
            "Most Popular",
            Comparator.comparingLong(Product::getViewCount).reversed()
    ),

    HIGHEST_RATED(
            5,
            "Highest Rated",
            Comparator.comparingDouble(Product::getAverageRating).reversed()
    );

    private final int choice;
    private final String label;
    private final Comparator<Product> comparator;

    ProductSortOption(
            int choice,
            String label,
            Comparator<Product> comparator
    ) {
        this.choice = choice;
        this.label = label;
        this.comparator = comparator;
    }

    public int getChoice() {
        return choice;
    }

    public String getLabel() {
        return label;
    }

    public Comparator<Product> getComparator() {
        return comparator;
    }

    public static ProductSortOption fromChoice(int choice) {
        for (ProductSortOption option : values()) {
            if (option.choice == choice) {
                return option;
            }
        }

        throw new IllegalArgumentException("Invalid sort option.");
    }
}