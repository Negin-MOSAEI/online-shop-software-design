package org.example.service;

import org.example.infrastructure.id.UuidGenerator;
import org.example.infrastructure.persistence.memory.InMemoryAddressRepository;
import org.example.infrastructure.persistence.memory.InMemoryCartRepository;
import org.example.infrastructure.persistence.memory.InMemoryCategoryRepository;
import org.example.infrastructure.persistence.memory.InMemoryProductRepository;
import org.example.infrastructure.persistence.memory.InMemoryUserRepository;
import org.example.model.entity.Product;
import org.example.model.exception.DomainException;

import org.example.model.vo.Money;
import org.example.repository.CartRepository;
import org.example.repository.ProductRepository;
import org.example.security.PasswordHasher;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CartServiceTest {

    private CartService cartService;
    private ProductRepository productRepository;

    @BeforeEach
    void setUp() {
        UserService userService = new UserService(
                new InMemoryUserRepository(),
                new InMemoryAddressRepository(),
                new PasswordHasher(),
                new UuidGenerator()
        );

        userService.register(
                "Test User",
                "cart-test@example.com",
                null,
                "password123"
        );
        userService.login("cart-test@example.com", "password123");

        productRepository = new InMemoryProductRepository();

        CategoryService categoryService =
                new CategoryService(new InMemoryCategoryRepository());

        CatalogService catalogService =
                new CatalogService(categoryService, productRepository);

        CartRepository cartRepository = new InMemoryCartRepository();

        cartService = new CartService(
                userService,
                catalogService,
                cartRepository,
                new UuidGenerator()
        );

        productRepository.save(product("product-1", "Keyboard", "25.00", 10));
        productRepository.save(product("product-2", "Mouse", "15.00", 5));
    }

    @Test
    void shouldAddProductToCart() {
        cartService.addProduct("product-1", 2);

        assertEquals(1, cartService.getCartItemCount());
        assertEquals(2L, cartService.getTotalQuantity());
        assertFalse(cartService.isCartEmpty());
        assertEquals(2, cartService.getCartItems().get(0).getQuantity());
    }

    @Test
    void shouldIncreaseQuantityWhenAddingSameProductAgain() {
        cartService.addProduct("product-1", 2);
        cartService.addProduct("product-1", 3);

        assertEquals(1, cartService.getCartItemCount());
        assertEquals(5L, cartService.getTotalQuantity());
        assertEquals(5, cartService.getCartItems().get(0).getQuantity());
    }

    @Test
    void shouldRejectNonPositiveQuantity() {
        assertThrows(
                DomainException.class,
                () -> cartService.addProduct("product-1", 0)
        );

        assertThrows(
                DomainException.class,
                () -> cartService.addProduct("product-1", -1)
        );
    }

    @Test
    void shouldRejectQuantityExceedingAvailableStock() {
        assertThrows(
                DomainException.class,
                () -> cartService.addProduct("product-1", 11)
        );
    }

    @Test
    void shouldCheckCombinedQuantityAgainstStock() {
        cartService.addProduct("product-1", 7);

        assertThrows(
                DomainException.class,
                () -> cartService.addProduct("product-1", 4)
        );

        assertEquals(7, cartService.getCartItems().get(0).getQuantity());
    }

    @Test
    void shouldUpdateProductQuantity() {
        cartService.addProduct("product-1", 2);

        cartService.updateProductQuantity("product-1", 6);

        assertEquals(6, cartService.getCartItems().get(0).getQuantity());
        assertEquals(6L, cartService.getTotalQuantity());
    }

    @Test
    void shouldRejectUpdateWithQuantityExceedingStock() {
        cartService.addProduct("product-1", 2);

        assertThrows(
                DomainException.class,
                () -> cartService.updateProductQuantity("product-1", 11)
        );

        assertEquals(2, cartService.getCartItems().get(0).getQuantity());
    }

    @Test
    void shouldRemoveProductFromCart() {
        cartService.addProduct("product-1", 2);
        cartService.addProduct("product-2", 1);

        cartService.removeProduct("product-1");

        assertEquals(1, cartService.getCartItemCount());
        assertEquals("product-2",
                cartService.getCartItems().get(0).getProductId());
    }

    @Test
    void shouldClearCart() {
        cartService.addProduct("product-1", 2);
        cartService.addProduct("product-2", 1);

        cartService.clearCart();

        assertTrue(cartService.isCartEmpty());
        assertEquals(0, cartService.getCartItemCount());
        assertEquals(0L, cartService.getTotalQuantity());
    }

    @Test
    void shouldCalculateCartTotal() {
        cartService.addProduct("product-1", 2);
        cartService.addProduct("product-2", 3);

        assertEquals(
                Money.of("95.00"),
                cartService.calculateCartTotal()
        );
    }

    @Test
    void shouldReturnZeroTotalForEmptyCart() {
        assertTrue(cartService.isCartEmpty());
        assertEquals(Money.zero(), cartService.calculateCartTotal());
    }

    private Product product(
            String id,
            String name,
            String price,
            int stock
    ) {
        return new Product(
                id,
                name,
                "Test description",
                "Test brand",
                Money.of(price),
                "category-1",
                stock
        );
    }
}


