package org.example.service;

import org.example.model.entity.Product;
import org.example.model.exception.DomainException;
import org.example.model.exception.ValidationException;
import org.example.model.enums.ProductSortOption;
import org.example.model.vo.ProductFilter;
import org.example.repository.ProductRepository;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

public class CatalogService {
    private static final int MAX_SEARCH_KEYWORD_LENGTH = 100;
    private final CategoryService categoryService;
    private final ProductRepository productRepository;

    public CatalogService(CategoryService categoryService, ProductRepository productRepository) {
        if (categoryService == null || productRepository == null) {
            throw new DomainException("Dependencies cannot be null.");
        }
        this.categoryService = categoryService;
        this.productRepository = productRepository;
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
}