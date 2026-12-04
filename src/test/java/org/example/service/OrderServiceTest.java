package org.example.service;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.infrastructure.persistence.jdbc.JdbcAddressRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCartRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCheckoutRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCategoryRepository;
import org.example.infrastructure.persistence.jdbc.JdbcOrderRepository;
import org.example.infrastructure.persistence.jdbc.JdbcPaymentRepository;
import org.example.infrastructure.persistence.jdbc.JdbcPaymentConfirmationRepository;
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
import org.example.model.vo.CartItem;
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
            new JdbcUserRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcAddressRepository addressRepository =
            new JdbcAddressRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcCategoryRepository categoryRepository =
            new JdbcCategoryRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcProductRepository productRepository =
            new JdbcProductRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcCartRepository cartRepository =
            new JdbcCartRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final OrderRepository orderRepository =
            new JdbcOrderRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final PaymentRepository paymentRepository =
            new JdbcPaymentRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcCheckoutRepository checkoutRepository =
            new JdbcCheckoutRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

    private final JdbcPaymentConfirmationRepository paymentConfirmationRepository =
            new JdbcPaymentConfirmationRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());
    private final org.example.infrastructure.persistence.jdbc.JdbcCancellationRepository cancellationRepository =
            new org.example.infrastructure.persistence.jdbc.JdbcCancellationRepository(
                    new org.example.infrastructure.persistence.EnvConnectionProvider()
            );

    private UserService userService;
    private CategoryService categoryService;
    private CatalogService catalogService;
    private ProductAdminService productAdminService;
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
                addressRepository,
                new org.example.security.PasswordHasher(),
                new org.example.infrastructure.id.UuidGenerator()
        );

        categoryService = new CategoryService(categoryRepository);

        catalogService = new CatalogService(
                categoryService,
                productRepository
        );

        productAdminService = new ProductAdminService(
                categoryService,
                productRepository,
                new org.example.infrastructure.persistence.jdbc.JdbcProductInventoryRepository(new org.example.infrastructure.persistence.EnvConnectionProvider()),
                new org.example.infrastructure.persistence.jdbc.JdbcStockChangeRepository(new org.example.infrastructure.persistence.EnvConnectionProvider()),
                catalogService
        );

        cartService = new CartService(
                userService,
                catalogService,
                cartRepository,
                new org.example.infrastructure.id.UuidGenerator()
        );

        orderService = new OrderService(
                userService,
                cartService,
                catalogService,
                checkoutRepository,
                orderRepository,
                paymentRepository,
                paymentConfirmationRepository,
                new org.example.infrastructure.id.UuidGenerator()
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

        productAdminService.addProduct(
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
                    "DELETE FROM stock_changes WHERE product_id = ?",
                    productId
            );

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
                catalogService.getProductById(productId);

        assertEquals(
                INITIAL_STOCK - ORDER_QUANTITY,
                updatedProduct.getStockQuantity()
        );

        // The customer's cart should be empty after placing the order.
        assertTrue(cartService.isCartEmpty());
    }

    @Test
    void checkoutShouldRejectStaleCartSnapshot() {
        // Create a valid order to reuse its matching order items.
        cartService.addProduct(productId, ORDER_QUANTITY);
        Order existingOrder = orderService.placeOrder(addressId);

        // Add the same items to the cart for another checkout.
        cartService.addProduct(productId, ORDER_QUANTITY);

        // Capture the cart before it changes.
        var staleCartItems = cartService.getCartItems();

        int stockBeforeCheckout =
                catalogService.getProductById(productId)
                        .getStockQuantity();

        // Change the persisted cart after taking the snapshot.
        cartService.updateProductQuantity(
                productId,
                ORDER_QUANTITY + 1
        );

        Payment payment = new Payment(
                UUID.randomUUID().toString(),
                existingOrder.getId(),
                existingOrder.getTotalAmount()
        );

        assertThrows(
                IllegalStateException.class,
                () -> checkoutRepository.completeCheckout(
                        userId,
                        staleCartItems,
                        existingOrder,
                        payment
                )
        );

        // No stock should be deducted.
        assertEquals(
                stockBeforeCheckout,
                catalogService.getProductById(productId)
                        .getStockQuantity()
        );

        // The updated cart must remain intact.
        assertEquals(
                ORDER_QUANTITY + 1,
                cartService.getCartItems().get(0).getQuantity()
        );
    }

    @Test
    void checkoutFailureShouldRollbackStockHistoryAndCartChanges()
            throws SQLException {
        // First, complete a valid checkout.
        cartService.addProduct(productId, ORDER_QUANTITY);

        Order existingOrder = orderService.placeOrder(addressId);

        int stockBeforeFailedCheckout =
                catalogService.getProductById(productId)
                        .getStockQuantity();

        int historyCountBeforeFailedCheckout = queryInt(
                "SELECT COUNT(*) FROM stock_changes WHERE product_id = ?",
                productId
        );

        // Add the product again for another checkout attempt.
        cartService.addProduct(productId, ORDER_QUANTITY);

        var cartItems = cartService.getCartItems();

        // Reusing the existing order ID forces the order INSERT to fail.
        // This happens after the repository has already decreased stock.
        Payment duplicatePayment = new Payment(
                UUID.randomUUID().toString(),
                existingOrder.getId(),
                existingOrder.getTotalAmount()
        );

        assertThrows(
                IllegalStateException.class,
                () -> checkoutRepository.completeCheckout(
                        userId,
                        cartItems,
                        existingOrder,
                        duplicatePayment
                )
        );

        // Stock changes must have been rolled back.
        assertEquals(
                stockBeforeFailedCheckout,
                catalogService.getProductById(productId)
                        .getStockQuantity()
        );

        // The stock history INSERT must also have been rolled back.
        assertEquals(
                historyCountBeforeFailedCheckout,
                queryInt(
                        "SELECT COUNT(*) FROM stock_changes WHERE product_id = ?",
                        productId
                )
        );

        // The cart must remain unchanged because checkout did not complete.
        assertFalse(cartService.isCartEmpty());
        assertEquals(ORDER_QUANTITY, cartService.getTotalQuantity());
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
    void paymentAmountMismatchShouldPersistFailedStatus() {
        cartService.addProduct(productId, ORDER_QUANTITY);

        Order order = orderService.placeOrder(addressId);

        assertThrows(
                org.example.model.exception.DomainException.class,
                () -> orderService.verifyPayment(
                        order.getId(),
                        "TX-MISMATCH-" + UUID.randomUUID(),
                        Money.of("200.00")
                )
        );

        Payment savedPayment =
                paymentRepository.findByOrderId(order.getId())
                        .orElseThrow();

        Order savedOrder =
                orderRepository.findById(order.getId())
                        .orElseThrow();

        assertEquals(PaymentStatus.FAILED, savedPayment.getStatus());
        assertEquals(OrderStatus.PENDING, savedOrder.getStatus());
        assertFalse(savedOrder.isPaid());
    }

    @Test
    void paymentConfirmationFailureShouldRollbackPaymentChanges()
            throws SQLException {
        cartService.addProduct(productId, ORDER_QUANTITY);

        Order order = orderService.placeOrder(addressId);

        // Simulate another operation cancelling the order.
        executeUpdate(
                "UPDATE orders SET status = 'CANCELLED' WHERE id = ?",
                order.getId()
        );

        Payment payment =
                paymentRepository.findByOrderId(order.getId()).orElseThrow();

        payment.verifyTransaction(
                new org.example.model.vo.PaymentTransaction(
                        "TX-ROLLBACK-" + UUID.randomUUID(),
                        order.getTotalAmount()
                )
        );

        // Payment update and transaction insertion happen before
        // the guarded order update, which must fail for a cancelled order.
        assertThrows(
                IllegalStateException.class,
                () -> paymentConfirmationRepository.confirmPayment(
                        payment, order)
        );

        // The payment update must have been rolled back.
        Payment unchangedPayment =
                paymentRepository.findByOrderId(order.getId()).orElseThrow();

        assertEquals(PaymentStatus.PENDING, unchangedPayment.getStatus());
        assertTrue(unchangedPayment.getTransactions().isEmpty());

        // The order remains cancelled.
        Order unchangedOrder =
                orderRepository.findById(order.getId()).orElseThrow();

        assertEquals(OrderStatus.CANCELLED, unchangedOrder.getStatus());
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

    @Test
    void cancellationShouldRestoreStockAndBeIdempotent() throws SQLException {
        cartService.addProduct(productId, ORDER_QUANTITY);
        Order order = orderService.placeOrder(addressId);

        int stockAfterCheckout = queryInt(
                "SELECT stock_quantity FROM products WHERE id = ?",
                productId
        );

        int historyBeforeCancellation = queryInt(
                "SELECT COUNT(*) FROM stock_changes WHERE product_id = ?",
                productId
        );

        assertTrue(cancellationRepository.cancelAndRestock(
                order.getId(),
                "REFUND-" + UUID.randomUUID()
        ));

        assertEquals(
                stockAfterCheckout + ORDER_QUANTITY,
                queryInt(
                        "SELECT stock_quantity FROM products WHERE id = ?",
                        productId
                )
        );

        assertEquals(
                historyBeforeCancellation + 1,
                queryInt(
                        "SELECT COUNT(*) FROM stock_changes WHERE product_id = ?",
                        productId
                )
        );

        Order cancelledOrder =
                orderRepository.findById(order.getId()).orElseThrow();

        assertEquals(OrderStatus.CANCELLED, cancelledOrder.getStatus());

        // Repeating cancellation must not restore stock or add history again.
        assertFalse(cancellationRepository.cancelAndRestock(
                order.getId(),
                "REFUND-" + UUID.randomUUID()
        ));

        assertEquals(
                stockAfterCheckout + ORDER_QUANTITY,
                queryInt(
                        "SELECT stock_quantity FROM products WHERE id = ?",
                        productId
                )
        );

        assertEquals(
                historyBeforeCancellation + 1,
                queryInt(
                        "SELECT COUNT(*) FROM stock_changes WHERE product_id = ?",
                        productId
                )
        );
    }

    @Test
    void cancellationShouldRefundSuccessfulPayment() throws SQLException {
        cartService.addProduct(productId, ORDER_QUANTITY);
        Order order = orderService.placeOrder(addressId);

        orderService.verifyPayment(
                order.getId(),
                "TX-CANCEL-" + UUID.randomUUID(),
                order.getTotalAmount()
        );

        assertTrue(cancellationRepository.cancelAndRestock(
                order.getId(),
                "REFUND-" + UUID.randomUUID()
        ));

        Payment refundedPayment =
                paymentRepository.findByOrderId(order.getId()).orElseThrow();

        assertEquals(PaymentStatus.REFUNDED, refundedPayment.getStatus());
        assertEquals(2, refundedPayment.getTransactions().size());

        assertEquals(
                1,
                queryInt(
                        """
                        SELECT COUNT(*)
                        FROM payment_transactions pt
                        JOIN payments p ON p.id = pt.payment_id
                        WHERE p.order_id = ?
                          AND pt.transaction_id LIKE 'REFUND-%'
                        """,
                        order.getId()
                )
        );

        Order cancelledOrder =
                orderRepository.findById(order.getId()).orElseThrow();

        assertEquals(OrderStatus.CANCELLED, cancelledOrder.getStatus());
    }

    @Test
    void cancellationFailureShouldRollbackStockPaymentAndOrder()
            throws SQLException {
        cartService.addProduct(productId, ORDER_QUANTITY);
        Order order = orderService.placeOrder(addressId);

        Payment successfulPayment = orderService.verifyPayment(
                order.getId(),
                "TX-ROLLBACK-CANCEL-" + UUID.randomUUID(),
                order.getTotalAmount()
        );

        String duplicateTransactionId = successfulPayment.getTransactions()
                .get(0)
                .getTransactionId();

        int stockBeforeCancellation = queryInt(
                "SELECT stock_quantity FROM products WHERE id = ?",
                productId
        );

        int historyBeforeCancellation = queryInt(
                "SELECT COUNT(*) FROM stock_changes WHERE product_id = ?",
                productId
        );

        // The duplicate transaction ID violates the payment transaction
        // unique constraint after stock and payment updates have begun.
        assertThrows(
                IllegalStateException.class,
                () -> cancellationRepository.cancelAndRestock(
                        order.getId(),
                        duplicateTransactionId
                )
        );

        assertEquals(
                stockBeforeCancellation,
                queryInt(
                        "SELECT stock_quantity FROM products WHERE id = ?",
                        productId
                )
        );

        assertEquals(
                historyBeforeCancellation,
                queryInt(
                        "SELECT COUNT(*) FROM stock_changes WHERE product_id = ?",
                        productId
                )
        );

        Payment unchangedPayment =
                paymentRepository.findByOrderId(order.getId()).orElseThrow();

        assertEquals(PaymentStatus.SUCCESSFUL, unchangedPayment.getStatus());
        assertEquals(1, unchangedPayment.getTransactions().size());

        Order unchangedOrder =
                orderRepository.findById(order.getId()).orElseThrow();

        assertEquals(OrderStatus.CONFIRMED, unchangedOrder.getStatus());
    }

    @Test
    void cancellationShouldRejectProcessingOrder() throws SQLException {
        cartService.addProduct(productId, ORDER_QUANTITY);
        Order order = orderService.placeOrder(addressId);

        // A processing order is outside the allowed cancellation states.
        executeUpdate(
                "UPDATE orders SET status = 'PROCESSING' WHERE id = ?",
                order.getId()
        );

        int stockBeforeCancellation = queryInt(
                "SELECT stock_quantity FROM products WHERE id = ?",
                productId
        );

        assertThrows(
                IllegalStateException.class,
                () -> cancellationRepository.cancelAndRestock(
                        order.getId(),
                        "REFUND-" + UUID.randomUUID()
                )
        );

        assertEquals(
                stockBeforeCancellation,
                queryInt(
                        "SELECT stock_quantity FROM products WHERE id = ?",
                        productId
                )
        );

        Order unchangedOrder =
                orderRepository.findById(order.getId()).orElseThrow();

        assertEquals(OrderStatus.PROCESSING, unchangedOrder.getStatus());
    }
    private int queryInt(String sql, String value)
            throws SQLException {

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement =
                     connection.prepareStatement(sql)) {

            statement.setString(1, value);

            try (var result = statement.executeQuery()) {
                if (!result.next()) {
                    throw new SQLException("Query returned no rows.");
                }

                return result.getInt(1);
            }
        }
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



