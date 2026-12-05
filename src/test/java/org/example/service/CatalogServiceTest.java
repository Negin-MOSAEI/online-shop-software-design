package org.example.service;

import org.example.infrastructure.persistence.memory.InMemoryCategoryRepository;
import org.example.infrastructure.persistence.memory.InMemoryProductRepository;
import org.example.model.entity.Category;
import org.example.model.entity.Product;
import org.example.model.enums.ProductSortOption;
import org.example.model.exception.NotFoundException;
import org.example.model.vo.Money;
import org.example.model.vo.ProductFilter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CatalogServiceTest {

    private CatalogService catalogService;
    private InMemoryProductRepository productRepository;
    private CategoryService categoryService;

    @BeforeEach
    void setUp() {
        productRepository = new InMemoryProductRepository();

        categoryService =
                new CategoryService(new InMemoryCategoryRepository());

        categoryService.addCategory(
                new Category("category-1", "Electronics", "Electronic products")
        );

        catalogService = new CatalogService(
                categoryService,
                productRepository
        );

        productRepository.save(product(
                "product-1", "Phone Alpha", "Acme",
                "150.00", 10, true,
                LocalDateTime.of(2026, 1, 1, 10, 0),
                4.5, 10, 20
        ));

        productRepository.save(product(
                "product-2", "Phone Beta", "OtherBrand",
                "250.00", 0, true,
                LocalDateTime.of(2026, 2, 1, 10, 0),
                3.5, 5, 10
        ));

        productRepository.save(product(
                "product-3", "Inactive Phone", "Acme",
                "100.00", 5, false,
                LocalDateTime.of(2026, 3, 1, 10, 0),
                5.0, 2, 30
        ));
    }

    @Test
    void shouldReturnOnlyActiveProducts() {
        List<Product> products = catalogService.getAllProducts();

        assertEquals(2, products.size());
        assertTrue(products.stream().allMatch(Product::isActive));
    }

    @Test
    void shouldFindActiveProductById() {
        Product product = catalogService.getProductById("product-1");

        assertEquals("Phone Alpha", product.getName());
    }

    @Test
    void shouldRejectMissingOrInactiveProductInPublicLookup() {
        assertThrows(
                NotFoundException.class,
                () -> catalogService.getProductById("missing")
        );

        assertThrows(
                NotFoundException.class,
                () -> catalogService.getProductById("product-3")
        );
    }

    @Test
    void shouldFindProductIncludingInactive() {
        Product product =
                catalogService.getProductByIdIncludingInactive("product-3");

        assertNotNull(product);
        assertFalse(product.isActive());
    }

    @Test
    void shouldReturnOptionalWhenFindingProductById() {
        assertTrue(catalogService.findProductById("product-1").isPresent());
        assertTrue(catalogService.findProductById("missing").isEmpty());
    }

    @Test
    void shouldSearchProductsCaseInsensitively() {
        List<Product> results = catalogService.searchProducts("pHoNe");

        assertEquals(2, results.size());
        assertTrue(results.stream()
                .allMatch(p -> p.getName().toLowerCase().contains("phone")));
    }

    @Test
    void shouldReturnAllActiveProductsForBlankSearch() {
        assertEquals(2, catalogService.searchProducts("  ").size());
        assertEquals(2, catalogService.searchProducts(null).size());
    }

    @Test
    void shouldFilterProductsByMultipleCriteria() {
        ProductFilter filter = new ProductFilter(
                "category-1",
                "phone",
                "Acme",
                Money.of("100.00"),
                Money.of("200.00"),
                4.0,
                5.0,
                true
        );

        List<Product> results = catalogService.filterProducts(filter);

        assertEquals(1, results.size());
        assertEquals("product-1", results.get(0).getId());
    }

    @Test
    void shouldSortProductsByAscendingPrice() {
        List<Product> products = catalogService.getAllProducts();

        List<Product> sorted = catalogService.sortProducts(
                products,
                ProductSortOption.PRICE_ASC
        );

        assertEquals("product-1", sorted.get(0).getId());
        assertEquals("product-2", sorted.get(1).getId());
    }

    @Test
    void shouldSortProductsByDescendingPrice() {
        List<Product> products = catalogService.getAllProducts();

        List<Product> sorted = catalogService.sortProducts(
                products,
                ProductSortOption.PRICE_DESC
        );

        assertEquals("product-2", sorted.get(0).getId());
        assertEquals("product-1", sorted.get(1).getId());
    }

    @Test
    void shouldSortProductsByRating() {
        List<Product> products = catalogService.getAllProducts();

        List<Product> sorted = catalogService.sortProducts(
                products,
                ProductSortOption.HIGHEST_RATED
        );

        assertEquals("product-1", sorted.get(0).getId());
    }

    @Test
    void shouldSortProductsByPopularity() {
        List<Product> products = catalogService.getAllProducts();

        List<Product> sorted = catalogService.sortProducts(
                products,
                ProductSortOption.MOST_POPULAR
        );

        assertEquals("product-1", sorted.get(0).getId());
    }

    @Test
    void shouldRecordProductView() {
        long initialViews = catalogService
                .getProductById("product-1")
                .getViewCount();

        catalogService.recordProductView("product-1");

        long updatedViews = catalogService
                .getProductById("product-1")
                .getViewCount();

        assertEquals(initialViews + 1, updatedViews);
    }

    @Test
    void shouldReturnProductsByCategory() {
        List<Product> products =
                catalogService.getProductsByCategory("category-1");

        assertEquals(2, products.size());
        assertTrue(products.stream().allMatch(Product::isActive));
    }

    private Product product(
            String id,
            String name,
            String brand,
            String price,
            int stock,
            boolean active,
            LocalDateTime createdAt,
            double rating,
            int reviewCount,
            long viewCount
    ) {
        return new Product(
                id,
                name,
                "Test description",
                brand,
                Money.of(price),
                "category-1",
                stock,
                active,
                createdAt,
                rating,
                reviewCount,
                viewCount
        );
    }
}
