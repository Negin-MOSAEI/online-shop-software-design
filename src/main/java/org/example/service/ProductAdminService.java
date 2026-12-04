package org.example.service;

import org.example.model.entity.Product;
import org.example.model.entity.User;

import org.example.model.exception.DomainException;
import org.example.model.exception.ConflictException;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;
import org.example.model.vo.StockChange;
import org.example.repository.ProductInventoryRepository;
import org.example.repository.ProductRepository;
import org.example.repository.StockChangeRepository;

public class ProductAdminService {
    private final CategoryService categoryService;
    private final ProductRepository productRepository;
    private final ProductInventoryRepository productInventoryRepository;
    private final StockChangeRepository stockChangeRepository;
    private final CatalogService catalogService;
    private final AuthorizationPolicy authorizationPolicy;

    public ProductAdminService(
            CategoryService categoryService,
            ProductRepository productRepository,
            ProductInventoryRepository productInventoryRepository,
            StockChangeRepository stockChangeRepository,
            CatalogService catalogService
    ) {
        this(
                categoryService,
                productRepository,
                productInventoryRepository,
                stockChangeRepository,
                catalogService,
                new AuthorizationPolicy()
        );
    }

    public ProductAdminService(
            CategoryService categoryService,
            ProductRepository productRepository,
            ProductInventoryRepository productInventoryRepository,
            StockChangeRepository stockChangeRepository,
            CatalogService catalogService,
            AuthorizationPolicy authorizationPolicy
    ) {
        if (categoryService == null || productRepository == null
                || productInventoryRepository == null || stockChangeRepository == null
                || catalogService == null || authorizationPolicy == null) {
            throw new DomainException("Dependencies cannot be null.");
        }
        this.categoryService = categoryService;
        this.productRepository = productRepository;
        this.productInventoryRepository = productInventoryRepository;
        this.stockChangeRepository = stockChangeRepository;
        this.catalogService = catalogService;
        this.authorizationPolicy = authorizationPolicy;
    }

public void addProduct(Product product) {
        if (product == null) {
            throw new DomainException("Product cannot be null.");
        }

        categoryService.getCategoryById(product.getCategoryId());

        if (productRepository.findById(product.getId()).isPresent()) {
            throw new ConflictException("Product already exists.");
        }

        productRepository.save(product);
    }

public void setProductActive(String id, boolean active) {
        Product product = catalogService.getProductByIdIncludingInactive(id);

        if (active) {
            categoryService.getCategoryById(product.getCategoryId());
            product.activate();
        } else {
            product.deactivate();
        }

        productRepository.update(product);
    }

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

        Product product = catalogService.getProductByIdIncludingInactive(id);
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

        Product product = catalogService.getProductByIdIncludingInactive(id);
        product.deactivate();
        productRepository.update(product);
    }

private void ensureAdmin(User user) {
        authorizationPolicy.requireAdmin(user);
    }
}