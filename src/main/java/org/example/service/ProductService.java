package org.example.service;

import org.example.infrastructure.persistence.memory.InMemoryProductRepository;
import org.example.model.entity.Product;
import org.example.model.entity.Review;
import org.example.model.entity.User;
import org.example.model.enums.ProductSortOption;
import org.example.model.enums.UserRole;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.CartItem;
import org.example.model.vo.Money;
import org.example.model.vo.ProductFilter;
import org.example.model.vo.ReviewContent;
import org.example.model.vo.StockChange;
import org.example.repository.ProductRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public class ProductService {

    private static final int MAX_SEARCH_KEYWORD_LENGTH = 100;

    private final org.example.repository.ReviewRepository reviewRepository;
    private final org.example.repository.StockChangeRepository stockChangeRepository;
    private final org.example.repository.ProductInventoryRepository productInventoryRepository;
    private final org.example.repository.ReviewSubmissionRepository reviewSubmissionRepository;
    private final ProductPurchaseVerifier purchaseVerifier;

    private final CategoryService categoryService;
    private final ProductRepository productRepository;

    public ProductService(CategoryService categoryService) {
        this(
                categoryService,
                new InMemoryProductRepository(),
                new org.example.infrastructure.persistence.memory.InMemoryReviewRepository()
        );
    }

    public ProductService(
            CategoryService categoryService,
            ProductRepository productRepository) {

        this(
                categoryService,
                productRepository,
                new org.example.infrastructure.persistence.memory.InMemoryReviewRepository()
        );
    }

    public ProductService(
            CategoryService categoryService,
            ProductRepository productRepository,
            org.example.repository.ReviewRepository reviewRepository) {

        this(
                categoryService,
                productRepository,
                reviewRepository,
                new org.example.infrastructure.persistence.memory.InMemoryStockChangeRepository(
                        productRepository)
        );
    }

    public ProductService(
            CategoryService categoryService,
            ProductRepository productRepository,
            org.example.repository.ReviewRepository reviewRepository,
            org.example.repository.StockChangeRepository stockChangeRepository) {

        this(
                categoryService,
                productRepository,
                reviewRepository,
                stockChangeRepository,
                new org.example.infrastructure.persistence.memory.InMemoryProductInventoryRepository(
                        productRepository,
                        stockChangeRepository)
        );
    }

    public ProductService(
            CategoryService categoryService,
            ProductRepository productRepository,
            org.example.repository.ReviewRepository reviewRepository,
            org.example.repository.StockChangeRepository stockChangeRepository,
            org.example.repository.ProductInventoryRepository productInventoryRepository) {

        this(
                categoryService,
                productRepository,
                reviewRepository,
                stockChangeRepository,
                productInventoryRepository,
                new org.example.infrastructure.persistence.memory.InMemoryReviewSubmissionRepository(
                        productRepository,
                        reviewRepository)
        );
    }

    public ProductService(
            CategoryService categoryService,
            ProductRepository productRepository,
            org.example.repository.ReviewRepository reviewRepository,
            org.example.repository.StockChangeRepository stockChangeRepository,
            org.example.repository.ProductInventoryRepository productInventoryRepository,
            org.example.repository.ReviewSubmissionRepository reviewSubmissionRepository) {

        this(
                categoryService,
                productRepository,
                reviewRepository,
                stockChangeRepository,
                productInventoryRepository,
                reviewSubmissionRepository,
                (userId, productId) -> false
        );
    }

    public ProductService(
            CategoryService categoryService,
            ProductRepository productRepository,
            org.example.repository.ReviewRepository reviewRepository,
            org.example.repository.StockChangeRepository stockChangeRepository,
            org.example.repository.ProductInventoryRepository productInventoryRepository,
            org.example.repository.ReviewSubmissionRepository reviewSubmissionRepository,
            ProductPurchaseVerifier purchaseVerifier) {

        if (categoryService == null
                || productRepository == null
                || reviewRepository == null
                || stockChangeRepository == null
                || productInventoryRepository == null
                || reviewSubmissionRepository == null
                || purchaseVerifier == null) {
            throw new DomainException("Dependencies cannot be null.");
        }

        this.categoryService = categoryService;
        this.productRepository = productRepository;
        this.reviewRepository = reviewRepository;
        this.stockChangeRepository = stockChangeRepository;
        this.productInventoryRepository = productInventoryRepository;
        this.reviewSubmissionRepository = reviewSubmissionRepository;
        this.purchaseVerifier = purchaseVerifier;
    }

    public void addProduct(Product product) {
        if (product == null) {
            throw new DomainException("Product cannot be null.");
        }

        categoryService.getCategoryById(product.getCategoryId());

        if (productRepository.findById(product.getId()).isPresent()) {
            throw new DomainException("Product already exists.");
        }

        productRepository.save(product);
    }

    public Product getProductById(String id) {
        Product product = productRepository.findById(id)
                .orElseThrow(() ->
                        new DomainException("Product not found or inactive."));

        if (!product.isActive()) {
            throw new DomainException("Product not found or inactive.");
        }

        return product;
    }

    public Product getProductByIdIncludingInactive(String id) {
        return productRepository.findById(id)
                .orElseThrow(() -> new DomainException("Product not found."));
    }

    public Optional<Product> findProductById(String id) {
        return productRepository.findById(id);
    }

    public void recordProductView(String id) {
        Product product = getProductById(id);
        product.recordView();
        productRepository.update(product);
    }

    public List<Product> getAllProducts() {
        return productRepository.findAll().stream()
                .filter(Product::isActive)
                .toList();
    }

    public List<Product> searchProducts(String keyword) {
        String q = keyword == null ? "" : keyword.trim();

        if (q.length() > MAX_SEARCH_KEYWORD_LENGTH) {
            throw new ValidationException(
                    "Search keyword cannot exceed "
                            + MAX_SEARCH_KEYWORD_LENGTH + " characters.");
        }

        String lower = q.toLowerCase();

        return getAllProducts().stream()
                .filter(product ->
                        product.getName().toLowerCase().contains(lower)
                        || product.getDescription().toLowerCase().contains(lower)
                        || product.getBrand().toLowerCase().contains(lower))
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
                .filter(product -> filter.getCategoryId() == null
                        || product.getCategoryId().equals(filter.getCategoryId()))
                .filter(product -> filter.getKeyword() == null
                        || product.getName().toLowerCase()
                        .contains(filter.getKeyword().toLowerCase()))
                .filter(product -> filter.getBrand() == null
                        || product.getBrand().equalsIgnoreCase(filter.getBrand()))
                .filter(product -> filter.getMinPrice() == null
                        || product.getPrice().compareTo(filter.getMinPrice()) >= 0)
                .filter(product -> filter.getMaxPrice() == null
                        || product.getPrice().compareTo(filter.getMaxPrice()) <= 0)
                .filter(product -> filter.getMinRating() == null
                        || product.getAverageRating() >= filter.getMinRating())
                .filter(product -> filter.getMaxRating() == null
                        || product.getAverageRating() <= filter.getMaxRating())
                .filter(product -> filter.getInStockOnly() == null
                        || !filter.getInStockOnly()
                        || product.isInStock())
                .toList();
    }

    public List<Product> sortProducts(
            List<Product> products, ProductSortOption option) {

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
                comparator = Comparator.comparingDouble(
                        Product::getAverageRating).reversed();
                break;
            default:
                comparator = Comparator.comparing(Product::getName);
        }

        return products.stream().sorted(comparator).toList();
    }

    public List<Product> getProductsByCategory(String categoryId) {
        categoryService.getCategoryById(categoryId);

        return getAllProducts().stream()
                .filter(product -> product.getCategoryId().equals(categoryId))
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

        productRepository.update(product);
    }

    /*
     * Decreases stock for all items of an order as one repository operation.
     * Validation is completed before any product is changed.
     */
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

    // Section 9: Inventory Management (US 28, US 29)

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

    // Section 10: Reviews and Ratings (US 30, US 31, US 32)

    public Review addReview(
            User user, String productId, int rating, String comment) {

        if (user == null) {
            throw new DomainException("User must be logged in to add a review.");
        }

        if (!purchaseVerifier.hasPurchased(user.getId(), productId)) {
            throw new DomainException(
                    "You can only review products you have purchased.");
        }

        Product product = getProductById(productId);
        ReviewContent content = new ReviewContent(rating, comment);

        Review review = new Review(
                UUID.randomUUID().toString(),
                user.getId(),
                product.getId(),
                content
        );

        reviewSubmissionRepository.saveReviewAndUpdateRating(review);

        return review;
    }

    public List<Review> getProductReviews(String productId) {
        Product product = getProductByIdIncludingInactive(productId);

        return reviewRepository.findByProductId(product.getId());
    }

    // Section 11: Admin Product Management (US 33, US 34, US 35)

    public Product createProductByAdmin(
            User admin, String id, String name, String description,
            String brand, Money price, String categoryId, int stockQuantity) {

        ensureAdmin(admin);
        categoryService.getCategoryById(categoryId);

        Product product = new Product(
                id, name, description, brand,
                price, categoryId, stockQuantity);

        StockChange initialStockChange = stockQuantity > 0
                ? new StockChange(
                        product.getId(),
                        stockQuantity,
                        "Initial inventory")
                : null;

        productInventoryRepository.saveWithInitialStock(
                product, initialStockChange);

        return product;
    }

    public Product updateProductByAdmin(
            User admin, String id, String name, String description,
            String brand, Money price, String categoryId, Integer newStock) {

        ensureAdmin(admin);

        Product product = getProductByIdIncludingInactive(id);
        categoryService.getCategoryById(categoryId);

        if (newStock != null && newStock < 0) {
            throw new ValidationException("Stock cannot be negative.");
        }

        product.updateDetails(name, description, brand, price, categoryId);

        int stockDelta = 0;
        if (newStock != null) {
            stockDelta = newStock - product.getStockQuantity();
        }

        // Persist product details before applying the stock transaction.
        productRepository.update(product);

        if (stockDelta != 0) {
            StockChange change = new StockChange(
                    product.getId(),
                    stockDelta,
                    "Admin product update"
            );

            // Stock and its history are persisted atomically by the repository.
            stockChangeRepository.changeStock(product, change);

            return productRepository.findById(product.getId())
                    .orElseThrow(() ->
                            new DomainException("Product not found after update."));
        }

        return product;
    }

    public void deactivateProductByAdmin(User admin, String id) {
        ensureAdmin(admin);

        Product product = getProductByIdIncludingInactive(id);
        product.deactivate();
        productRepository.update(product);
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
        if (user == null || user.getRole() != UserRole.ADMIN) {
            throw new DomainException(
                    "Only an authorized admin can perform this action.");
        }
    }
}







