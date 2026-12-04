package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.model.entity.Cart;
import org.example.model.entity.Category;
import org.example.model.entity.Product;
import org.example.model.entity.User;
import org.example.model.enums.UserRole;
import org.example.model.vo.CartItem;
import org.example.model.vo.ContactInfo;
import org.example.model.vo.Money;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JdbcCartRepositoryTest {

    private final JdbcCartRepository cartRepository =
            new JdbcCartRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcUserRepository userRepository =
            new JdbcUserRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcCategoryRepository categoryRepository =
            new JdbcCategoryRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcProductRepository productRepository =
            new JdbcProductRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private String userId;
    private String categoryId;
    private String productId;
    private String anotherProductId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();

        userId = UUID.randomUUID().toString();
        categoryId = UUID.randomUUID().toString();
        productId = UUID.randomUUID().toString();
        anotherProductId = UUID.randomUUID().toString();

        User user = new User(
                userId,
                "Cart Test User",
                new ContactInfo(
                        "cart-" + suffix + "@example.com",
                        null
                ),
                "test-password-hash",
                UserRole.CUSTOMER
        );

        userRepository.save(user);

        categoryRepository.save(new Category(
                categoryId,
                "Cart Test Category",
                "Category for cart repository tests"
        ));

        productRepository.save(new Product(
                productId,
                "Cart Test Product",
                "Product for cart repository tests",
                "Test Brand",
                Money.of("100.00"),
                categoryId,
                10
        ));

        productRepository.save(new Product(
                anotherProductId,
                "Another Cart Test Product",
                "Second product for cart repository tests",
                "Test Brand",
                Money.of("200.00"),
                categoryId,
                10
        ));
    }

    @AfterEach
    void tearDown() {
        // Deleting the user cascades to carts and cart_items.
        userRepository.deleteById(userId);

        // Cart item references are now removed.
        deleteProduct(anotherProductId);
        deleteProduct(productId);

        // Products have been removed, so the category can be deleted.
        deleteCategory(categoryId);
    }

    @Test
    void shouldSaveAndFindCartWithItems() {
        Cart cart = new Cart(
                UUID.randomUUID().toString(),
                userId
        );

        cart.addItem(new CartItem(productId, 2));
        cart.addItem(new CartItem(anotherProductId, 3));

        cartRepository.save(cart);

        Cart saved = cartRepository.findByUserId(userId)
                .orElseThrow();

        assertEquals(cart.getId(), saved.getId());
        assertEquals(userId, saved.getUserId());
        assertEquals(2, saved.getItemCount());
        assertEquals(5, saved.getTotalQuantity());

        assertEquals(2, saved.getItems().stream()
                .filter(item -> item.getProductId().equals(productId))
                .findFirst()
                .orElseThrow()
                .getQuantity());

        assertEquals(3, saved.getItems().stream()
                .filter(item -> item.getProductId().equals(anotherProductId))
                .findFirst()
                .orElseThrow()
                .getQuantity());
    }

    @Test
    void shouldReturnEmptyWhenUserHasNoCart() {
        assertTrue(cartRepository.findByUserId(userId).isEmpty());
    }

    @Test
    void shouldReplaceExistingCartItemsWhenSavedAgain() {
        Cart cart = new Cart(
                UUID.randomUUID().toString(),
                userId
        );

        cart.addItem(new CartItem(productId, 2));
        cartRepository.save(cart);

        Cart updatedCart = cartRepository.findByUserId(userId)
                .orElseThrow();

        updatedCart.clear();
        updatedCart.addItem(new CartItem(anotherProductId, 4));

        cartRepository.save(updatedCart);

        Cart saved = cartRepository.findByUserId(userId)
                .orElseThrow();

        assertEquals(cart.getId(), saved.getId());
        assertEquals(1, saved.getItemCount());
        assertEquals(anotherProductId,
                saved.getItems().get(0).getProductId());
        assertEquals(4, saved.getItems().get(0).getQuantity());
    }

    @Test
    void shouldRollbackAllChangesWhenAnItemCannotBeInserted() {
        Cart originalCart = new Cart(
                UUID.randomUUID().toString(),
                userId
        );

        originalCart.addItem(new CartItem(productId, 2));
        cartRepository.save(originalCart);

        Cart invalidCart = new Cart(
                originalCart.getId(),
                userId
        );

        invalidCart.addItem(new CartItem(anotherProductId, 5));
        invalidCart.addItem(new CartItem(
                UUID.randomUUID().toString(),
                1
        ));

        assertThrows(
                IllegalStateException.class,
                () -> cartRepository.save(invalidCart)
        );

        Cart saved = cartRepository.findByUserId(userId)
                .orElseThrow();

        assertEquals(1, saved.getItemCount());
        assertTrue(saved.containsProduct(productId));
        assertEquals(2, saved.getItems().get(0).getQuantity());
        assertFalse(saved.containsProduct(anotherProductId));
    }

    @Test
    void shouldSaveEmptyCartAndRemoveAllItems() {
        Cart cart = new Cart(
                UUID.randomUUID().toString(),
                userId
        );

        cart.addItem(new CartItem(productId, 2));
        cart.addItem(new CartItem(anotherProductId, 3));

        cartRepository.save(cart);

        cart.clear();
        cartRepository.save(cart);

        Cart saved = cartRepository.findByUserId(userId)
                .orElseThrow();

        assertTrue(saved.isEmpty());
        assertEquals(0, saved.getItemCount());
        assertEquals(0, saved.getTotalQuantity());
    }

    private void deleteProduct(String id) {
        String sql = "DELETE FROM products WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, id);
            statement.executeUpdate();

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not clean up test product.", e);
        }
    }

    private void deleteCategory(String id) {
        String sql = "DELETE FROM categories WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, id);
            statement.executeUpdate();

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not clean up test category.", e);
        }
    }
}
