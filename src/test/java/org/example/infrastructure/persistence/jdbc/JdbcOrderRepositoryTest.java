package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.model.entity.Category;
import org.example.model.entity.Order;
import org.example.model.entity.Product;
import org.example.model.entity.User;
import org.example.model.enums.OrderStatus;
import org.example.model.enums.UserRole;
import org.example.model.exception.ValidationException;
import org.example.model.vo.ContactInfo;
import org.example.model.vo.Money;
import org.example.model.vo.OrderItem;
import org.example.model.vo.ShippingAddress;
import org.example.repository.OrderRepository;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class JdbcOrderRepositoryTest {

    private final OrderRepository orderRepository =
            new JdbcOrderRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcUserRepository userRepository =
            new JdbcUserRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcCategoryRepository categoryRepository =
            new JdbcCategoryRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcProductRepository productRepository =
            new JdbcProductRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private String userId;
    private String categoryId;
    private String productId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();

        userId = UUID.randomUUID().toString();
        categoryId = UUID.randomUUID().toString();
        productId = UUID.randomUUID().toString();

        User user = new User(
                userId,
                "Order Test User",
                new ContactInfo(
                        "order-" + suffix + "@example.com",
                        null
                ),
                "test-password-hash",
                UserRole.CUSTOMER
        );

        userRepository.save(user);

        categoryRepository.save(new Category(
                categoryId,
                "Order Test Category",
                "Category for order repository tests"
        ));

        productRepository.save(new Product(
                productId,
                "Order Test Product",
                "Product for order repository tests",
                "Test Brand",
                Money.of("125.00"),
                categoryId,
                10
        ));
    }

    @AfterEach
    void tearDown() {
        // Orders must be removed before deleting their referenced user.
        deleteOrdersByUserId(userId);

        userRepository.deleteById(userId);

        // Products must be removed before their category.
        deleteProduct(productId);
        deleteCategory(categoryId);
    }

    @Test
    void shouldSaveAndFindOrderWithItemsAndShippingAddress() {
        Order order = createOrder(
                UUID.randomUUID().toString(),
                productId
        );

        orderRepository.save(order);

        Order saved = orderRepository.findById(order.getId())
                .orElseThrow();

        assertEquals(order.getId(), saved.getId());
        assertEquals(userId, saved.getUserId());
        assertEquals(order.getCreatedAt().plusNanos(500).truncatedTo(ChronoUnit.MICROS), saved.getCreatedAt());
        assertEquals(OrderStatus.PENDING, saved.getStatus());

        assertEquals(
                Money.of("250.00"),
                saved.getTotalAmount()
        );

        assertEquals(1, saved.getItems().size());

        OrderItem firstItem = saved.getItems().get(0);

        assertEquals(productId, firstItem.getProductId());
        assertEquals("Order Test Product", firstItem.getProductName());
        assertEquals(Money.of("125.00"), firstItem.getUnitPrice());
        assertEquals(2, firstItem.getQuantity());

        ShippingAddress address = saved.getShippingAddress();

        assertEquals("Test Recipient", address.getRecipientName());
        assertEquals("09123456789", address.getPhoneNumber());
        assertEquals("Tehran", address.getProvince());
        assertEquals("Tehran", address.getCity());
        assertEquals("Test Street", address.getStreet());
        assertEquals("1234567890", address.getPostalCode());
    }

    @Test
    void shouldFindOrdersByUserIdAndFindAllOrders() {
        Order order = createOrder(
                UUID.randomUUID().toString(),
                productId
        );

        orderRepository.save(order);

        List<Order> userOrders =
                orderRepository.findByUserId(userId);

        assertTrue(userOrders.stream()
                .anyMatch(saved -> saved.getId().equals(order.getId())));

        List<Order> allOrders = orderRepository.findAll();

        assertTrue(allOrders.stream()
                .anyMatch(saved -> saved.getId().equals(order.getId())));
    }

    @Test
    void shouldUpdateOrderStatus() {
        Order order = createOrder(
                UUID.randomUUID().toString(),
                productId
        );

        orderRepository.save(order);

        order.markPaid();
        order.updateStatus(OrderStatus.PROCESSING);
        order.updateStatus(OrderStatus.SHIPPED);
        orderRepository.update(order);

        Order saved = orderRepository.findById(order.getId())
                .orElseThrow();

        assertEquals(OrderStatus.SHIPPED, saved.getStatus());
    }

    @Test
    void shouldRollbackOrderWhenAnItemCannotBeInserted() {
        String orderId = UUID.randomUUID().toString();

        Order order = new Order(
                orderId,
                userId,
                List.of(
                        new OrderItem(
                                productId,
                                "Order Test Product",
                                Money.of("125.00"),
                                1
                        ),
                        new OrderItem(
                                UUID.randomUUID().toString(),
                                "Nonexistent Product",
                                Money.of("50.00"),
                                1
                        )
                ),
                createShippingAddress()
        );

        assertThrows(
                IllegalStateException.class,
                () -> orderRepository.save(order)
        );

        assertTrue(orderRepository.findById(orderId).isEmpty());
    }

    @Test
    void shouldVerifyProductPurchaseWithoutLoadingOrders() {
        Order order = createOrder(
                UUID.randomUUID().toString(),
                productId
        );

        orderRepository.save(order);

        // A pending order is not considered a completed purchase.
        assertFalse(
                orderRepository.hasUserPurchasedProduct(userId, productId)
        );

        // Confirming payment makes the product eligible for review.
        order.markPaid();
        orderRepository.update(order);

        assertTrue(
                orderRepository.hasUserPurchasedProduct(userId, productId)
        );

        // A different product must not be treated as purchased.
        assertFalse(
                orderRepository.hasUserPurchasedProduct(
                        userId,
                        UUID.randomUUID().toString()
                )
        );

        // Invalid arguments should safely return false.
        assertFalse(
                orderRepository.hasUserPurchasedProduct(null, productId)
        );
        assertFalse(
                orderRepository.hasUserPurchasedProduct(userId, " ")
        );
    }

    private Order createOrder(String orderId, String productId) {
        return new Order(
                orderId,
                userId,
                List.of(
                        new OrderItem(
                                productId,
                                "Order Test Product",
                                Money.of("125.00"),
                                2
                        )
                ),
                createShippingAddress(),
                LocalDateTime.now().minusDays(1),
                OrderStatus.PENDING
        );
    }

    private ShippingAddress createShippingAddress() {
        return new ShippingAddress(
                "Test Recipient",
                "09123456789",
                "Tehran",
                "Tehran",
                "Test Street",
                "1234567890"
        );
    }

    private void deleteOrdersByUserId(String id) {
        String sql = "DELETE FROM orders WHERE user_id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);
            statement.executeUpdate();

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not clean up test orders.", e);
        }
    }

    private void deleteProduct(String id) {
        String sql = "DELETE FROM products WHERE id = ?";

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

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
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);
            statement.executeUpdate();

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not clean up test category.", e);
        }
    }
}


