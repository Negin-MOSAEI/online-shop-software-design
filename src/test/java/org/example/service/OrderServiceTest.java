package org.example.service;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.infrastructure.persistence.jdbc.JdbcAddressRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCartRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCategoryRepository;
import org.example.infrastructure.persistence.jdbc.JdbcOrderRepository;
import org.example.infrastructure.persistence.jdbc.JdbcPaymentRepository;
import org.example.infrastructure.persistence.jdbc.JdbcProductRepository;
import org.example.infrastructure.persistence.jdbc.JdbcUserRepository;
import org.example.model.entity.Category;
import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.entity.Product;
import org.example.model.entity.User;
import org.example.model.enums.OrderStatus;
import org.example.model.enums.PaymentStatus;
import org.example.model.exception.DomainException;
import org.example.model.vo.Address;
import org.example.model.vo.Money;
import org.example.repository.OrderRepository;
import org.example.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class OrderServiceTest {

    private final JdbcUserRepository userRepository =
            new JdbcUserRepository();

    private final JdbcAddressRepository addressRepository =
            new JdbcAddressRepository();

    private final JdbcCategoryRepository categoryRepository =
            new JdbcCategoryRepository();

    private final JdbcProductRepository productRepository =
            new JdbcProductRepository();

    private final JdbcCartRepository cartRepository =
            new JdbcCartRepository();

    private final OrderRepository orderRepository =
            new JdbcOrderRepository();

    private final PaymentRepository paymentRepository =
            new JdbcPaymentRepository();

    private UserService userService;
    private CategoryService categoryService;
    private ProductService productService;
    private CartService cartService;
    private OrderService orderService;

    private String userId;
    private String categoryId;
    private String productId;
    private String addressId;

    private static final String TEST_PASSWORD = "test-password-123";
    private static final Money PRODUCT_PRICE = Money.of("125.00");
    private static final int INITIAL_STOCK = 10;
    private static final int ORDER_QUANTITY = 2;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();

        userService = new UserService(
                userRepository,
                addressRepository
        );

        categoryService = new CategoryService(categoryRepository);

        productService = new ProductService(
                categoryService,
                productRepository
        );

        cartService = new CartService(
                userService,
                productService,
                cartRepository
        );

        orderService = new OrderService(
                userService,
                cartService,
                productService,
                orderRepository,
                paymentRepository
        );

        // Create and log in a test customer.
        User user = userService.register(
                "Order Service Test User",
                "order-service-" + suffix + "@example.com",
                null,
                TEST_PASSWORD
        );

        userId = user.getId();

        userService.login(
                "order-service-" + suffix + "@example.com",
                TEST_PASSWORD
        );

        // Create a category and a product in the database.
        categoryId = UUID.randomUUID().toString();

        categoryService.addCategory(
                new Category(
                        categoryId,
                        "Order Test Category",
                        "Category for OrderService integration tests"
                )
        );

        productId = UUID.randomUUID().toString();

        productService.addProduct(
                new Product(
                        productId,
                        "Order Test Product",
                        "Product for OrderService integration tests",
                        "Test Brand",
                        PRODUCT_PRICE,
                        categoryId,
                        INITIAL_STOCK
                )
        );

        // Add a default shipping address to the logged-in user.
        addressId = UUID.randomUUID().toString();

        userService.addAddress(
                new Address(
                        addressId,
                        "Home",
                        "Test Recipient",
                        "Tehran",
                        "Tehran",
                        "Test Street",
                        "1234567890",
                        "09123456789",
                        true
                )
        );
    }

    @AfterEach
    void cleanUp() throws SQLException {
        if (userId != null) {
            // Delete dependent records before deleting the user.
            executeUpdate(
                    """
                    DELETE FROM payments
                    WHERE order_id IN (
                        SELECT id FROM orders WHERE user_id = ?
                    )
                    """,
                    userId
            );

            executeUpdate(
                    "DELETE FROM orders WHERE user_id = ?",
                    userId
            );

            executeUpdate(
                    """
                    DELETE FROM cart_items
                    WHERE cart_id IN (
                        SELECT id FROM carts WHERE user_id = ?
                    )
                    """,
                    userId
            );

            executeUpdate(
                    "DELETE FROM carts WHERE user_id = ?",
                    userId
            );

            executeUpdate(
                    "DELETE FROM user_addresses WHERE user_id = ?",
                    userId
            );

            executeUpdate(
                    "DELETE FROM users WHERE id = ?",
                    userId
            );
        }

        if (productId != null) {
            executeUpdate(
                    "DELETE FROM products WHERE id = ?",
                    productId
            );
        }

        if (categoryId != null) {
            executeUpdate(
                    "DELETE FROM categories WHERE id = ?",
                    categoryId
            );
        }
    }

    @Test
    void startCheckoutShouldRejectEmptyCart() {
        assertThrows(
                DomainException.class,
                () -> orderService.startCheckout()
        );
    }

    @Test
    void startCheckoutShouldCalculateTotalAmount() {
        cartService.addProduct(productId, ORDER_QUANTITY);

        Money total = orderService.startCheckout();

        assertEquals(
                0,
                total.compareTo(Money.of("250.00"))
        );
    }

    @Test
    void placeOrderShouldPersistOrderAndPaymentAndUpdateStock() {
        cartService.addProduct(productId, ORDER_QUANTITY);

        Order order = orderService.placeOrder(addressId);

        // The order should be persisted.
        assertTrue(
                orderRepository.findById(order.getId()).isPresent()
        );

        assertEquals(userId, order.getUserId());
        assertEquals(OrderStatus.PENDING, order.getStatus());

        assertEquals(
                0,
                order.getTotalAmount().compareTo(Money.of("250.00"))
        );

        // A pending payment should be created for the order.
        Payment payment =
                paymentRepository.findByOrderId(order.getId()).orElseThrow();

        assertEquals(PaymentStatus.PENDING, payment.getStatus());

        // The ordered quantity should be deducted from stock.
        Product updatedProduct =
                productService.getProductById(productId);

        assertEquals(
                INITIAL_STOCK - ORDER_QUANTITY,
                updatedProduct.getStockQuantity()
        );

        // The customer's cart should be empty after placing the order.
        assertTrue(cartService.isCartEmpty());
    }

    @Test
    void verifyPaymentShouldMarkPaymentAndOrderAsPaid() {
        cartService.addProduct(productId, ORDER_QUANTITY);

        Order order = orderService.placeOrder(addressId);

        Payment payment = orderService.verifyPayment(
                order.getId(),
                "TX-" + UUID.randomUUID(),
                Money.of("250.00")
        );

        assertEquals(
                PaymentStatus.SUCCESSFUL,
                payment.getStatus()
        );

        Order updatedOrder =
                orderRepository.findById(order.getId()).orElseThrow();

        assertTrue(updatedOrder.isPaid());
        assertEquals(
                OrderStatus.CONFIRMED,
                updatedOrder.getStatus()
        );

        assertTrue(
                orderService.hasUserPurchasedProduct(userId, productId)
        );
    }

    @Test
    void recordFailedPaymentShouldKeepOrderUnpaid() {
        cartService.addProduct(productId, ORDER_QUANTITY);

        Order order = orderService.placeOrder(addressId);

        Payment payment =
                orderService.recordFailedPayment(order.getId());

        assertEquals(
                PaymentStatus.FAILED,
                payment.getStatus()
        );

        Order unchangedOrder =
                orderRepository.findById(order.getId()).orElseThrow();

        assertFalse(unchangedOrder.isPaid());
        assertEquals(
                OrderStatus.PENDING,
                unchangedOrder.getStatus()
        );
    }

    private void executeUpdate(String sql, String value)
            throws SQLException {

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, value);
            statement.executeUpdate();
        }
    }
}
