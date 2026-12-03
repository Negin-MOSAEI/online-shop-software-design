package org.example.service;

import org.example.model.entity.Product;
import org.example.model.entity.Review;
import org.example.model.entity.User;
import org.example.model.enums.ProductSortOption;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;
import org.example.model.vo.ProductFilter;
import org.example.model.vo.ReviewContent;
import org.example.model.vo.StockChange;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class ProductService {

    private static final int MAX_SEARCH_KEYWORD_LENGTH = 100;

    private final Map<String, Product> productsById = new LinkedHashMap<>();
    private final Map<String, List<Review>> reviewsByProductId = new LinkedHashMap<>();
    private final Map<String, List<StockChange>> stockHistoryByProductId = new LinkedHashMap<>();
    private final CategoryService categoryService;

    public ProductService(CategoryService categoryService) {
        if (categoryService == null) {
            throw new DomainException("CategoryService cannot be null.");
        }
        this.categoryService = categoryService;
    }

    public void addProduct(Product product) {
        if (product == null) {
            throw new DomainException("Product cannot be null.");
        }
        categoryService.getCategoryById(product.getCategoryId());
        if (productsById.putIfAbsent(product.getId(), product) != null) {
            throw new DomainException("Product already exists.");
        }
    }

    public Product getProductById(String id) {
        Product product = productsById.get(id);
        if (product == null || !product.isActive()) {
            throw new DomainException("Product not found or inactive.");
        }
        return product;
    }

    public Product getProductByIdIncludingInactive(String id) {
        Product product = productsById.get(id);
        if (product == null) {
            throw new DomainException("Product not found.");
        }
        return product;
    }

    public Optional<Product> findProductById(String id) {
        return Optional.ofNullable(productsById.get(id));
    }

    public void recordProductView(String id) {
        getProductById(id).recordView();
    }

    public List<Product> getAllProducts() {
        return productsById.values().stream().filter(Product::isActive).toList();
    }

    public List<Product> searchProducts(String keyword) {
        String q = keyword == null ? "" : keyword.trim();
        if (q.length() > MAX_SEARCH_KEYWORD_LENGTH) {
            throw new ValidationException("Search keyword cannot exceed " + MAX_SEARCH_KEYWORD_LENGTH + " characters.");
        }
        String lower = q.toLowerCase();
        return getAllProducts().stream()
                .filter(p -> p.getName().toLowerCase().contains(lower)
                        || p.getDescription().toLowerCase().contains(lower)
                        || p.getBrand().toLowerCase().contains(lower))
                .toList();
    }

    public List<Product> filterProducts(ProductFilter filter) {
        if (filter == null) {
            throw new DomainException("Filter cannot be null.");
        }
        if (filter.getCategoryId() != null) {
            categoryService.getCategoryById(filter.getCategoryId());
        }
        return getAllProducts().stream()
                .filter(p -> filter.getCategoryId() == null
                        || p.getCategoryId().equals(filter.getCategoryId()))
                .filter(p -> filter.getKeyword() == null
                        || p.getName().toLowerCase().contains(filter.getKeyword().toLowerCase()))
                .filter(p -> filter.getBrand() == null
                        || p.getBrand().equalsIgnoreCase(filter.getBrand()))
                .filter(p -> filter.getMinPrice() == null
                        || p.getPrice().compareTo(filter.getMinPrice()) >= 0)
                .filter(p -> filter.getMaxPrice() == null
                        || p.getPrice().compareTo(filter.getMaxPrice()) <= 0)
                .filter(p -> filter.getMinRating() == null
                        || p.getAverageRating() >= filter.getMinRating())
                .filter(p -> filter.getMaxRating() == null
                        || p.getAverageRating() <= filter.getMaxRating())
                .filter(p -> filter.getInStockOnly() == null
                        || !filter.getInStockOnly()
                        || p.isInStock())
                .toList();
    }

    public List<Product> sortProducts(List<Product> products, ProductSortOption option) {
        if (products == null || option == null) {
            throw new DomainException("Inputs cannot be null.");
        }
        Comparator<Product> comparator;
        switch (option) {
            case PRICE_ASC:
                comparator = Comparator.comparing(Product::getPrice);
                break;
            case PRICE_DESC:
                comparator = Comparator.comparing(Product::getPrice).reversed();
                break;
            case NEWEST:
                comparator = Comparator.comparing(Product::getCreatedAt).reversed();
                break;
            case MOST_POPULAR:
                comparator = Comparator.comparingLong(Product::getViewCount).reversed();
                break;
            case HIGHEST_RATED:
                comparator = Comparator.comparingDouble(Product::getAverageRating).reversed();
                break;
            default:
                comparator = Comparator.comparing(Product::getName);
        }
        return products.stream().sorted(comparator).toList();
    }

    public List<Product> getProductsByCategory(String categoryId) {
        categoryService.getCategoryById(categoryId);
        return getAllProducts().stream()
                .filter(p -> p.getCategoryId().equals(categoryId))
                .toList();
    }

    public void setProductActive(String id, boolean active) {
        Product product = getProductByIdIncludingInactive(id);
        if (active) {
            categoryService.getCategoryById(product.getCategoryId());
            product.activate();
        } else {
            product.deactivate();
        }
    }

    // Section 9: Inventory Management (US 28, US 29)
    public List<Product> viewInventory(User admin) {
        ensureAdmin(admin);
        return List.copyOf(productsById.values());
    }

    public StockChange changeInventory(User admin, String productId, int delta, String reason) {
        ensureAdmin(admin);
        Product product = getProductByIdIncludingInactive(productId);
        product.changeStock(delta);
        StockChange change = new StockChange(product.getId(), delta, reason);
        stockHistoryByProductId
                .computeIfAbsent(product.getId(), k -> new ArrayList<>())
                .add(change);
        return change;
    }

    public List<StockChange> getStockHistory(User admin, String productId) {
        ensureAdmin(admin);
        getProductByIdIncludingInactive(productId);
        List<StockChange> history = stockHistoryByProductId.get(productId);
        return history == null ? List.of() : List.copyOf(history);
    }

    // Section 10: Reviews and Ratings (US 30, US 31, US 32)
    public Review addReview(User user, String productId, int rating,
                            String comment, boolean hasPurchasedProduct) {
        if (user == null) {
            throw new DomainException("User must be logged in to submit a review.");
        }
        if (!hasPurchasedProduct) {
            throw new DomainException("Only customers who have purchased this product can review or rate it.");
        }
        Product product = getProductById(productId);
        ReviewContent content = new ReviewContent(rating, comment);
        Review review = new Review(UUID.randomUUID().toString(), user.getId(), product.getId(), content);

        List<Review> productReviews = reviewsByProductId
                .computeIfAbsent(product.getId(), k -> new ArrayList<>());
        productReviews.add(review);

        double avg = productReviews.stream()
                .mapToInt(r -> r.getContent().getRating())
                .average()
                .orElse(0.0);
        double roundedAvg = Math.round(avg * 100.0) / 100.0;
        product.updateRatingSummary(roundedAvg, productReviews.size());
        return review;
    }

    public List<Review> getProductReviews(String productId) {
        Product product = getProductByIdIncludingInactive(productId);
        List<Review> list = reviewsByProductId.get(product.getId());
        return list == null ? List.of() : List.copyOf(list);
    }

    // Section 11: Admin Product Management (US 33, US 34, US 35)
    public Product createProductByAdmin(User admin, String id, String name, String description,
                                        String brand, Money price, String categoryId, int stockQuantity) {
        ensureAdmin(admin);
        categoryService.getCategoryById(categoryId);
        Product product = new Product(id, name, description, brand, price, categoryId, stockQuantity);
        addProduct(product);
        if (stockQuantity > 0) {
            stockHistoryByProductId
                    .computeIfAbsent(product.getId(), k -> new ArrayList<>())
                    .add(new StockChange(product.getId(), stockQuantity, "Initial inventory"));
        }
        return product;
    }

    public Product updateProductByAdmin(User admin, String id, String name, String description,
                                        String brand, Money price, String categoryId, Integer newStock) {
        ensureAdmin(admin);
        Product product = getProductByIdIncludingInactive(id);
        categoryService.getCategoryById(categoryId);
        product.updateDetails(name, description, brand, price, categoryId);
        if (newStock != null) {
            if (newStock < 0) {
                throw new ValidationException("Stock cannot be negative.");
            }
            int delta = newStock - product.getStockQuantity();
            if (delta != 0) {
                product.changeStock(delta);
                stockHistoryByProductId
                        .computeIfAbsent(product.getId(), k -> new ArrayList<>())
                        .add(new StockChange(product.getId(), delta, "Admin product update"));
            }
        }
        return product;
    }

    public void deactivateProductByAdmin(User admin, String id) {
        ensureAdmin(admin);
        Product product = getProductByIdIncludingInactive(id);
        product.deactivate();
    }

    private void ensureAdmin(User user) {
        if (user == null || user.getRole() != UserRole.ADMIN) {
            throw new DomainException("Only an authorized admin can perform this action.");
        }
    }
}
