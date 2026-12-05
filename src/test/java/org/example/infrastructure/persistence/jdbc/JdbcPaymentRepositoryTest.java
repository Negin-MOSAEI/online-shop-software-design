package org.example.infrastructure.persistence.jdbc;

import org.example.infrastructure.persistence.DatabaseConnection;
import org.example.model.entity.Category;
import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.entity.Product;
import org.example.model.entity.User;
import org.example.model.enums.OrderStatus;
import org.example.model.enums.PaymentStatus;
import org.example.model.enums.UserRole;
import org.example.model.exception.ValidationException;
import org.example.model.vo.ContactInfo;
import org.example.model.vo.Money;
import org.example.model.vo.OrderItem;
import org.example.model.vo.PaymentTransaction;
import org.example.model.vo.ShippingAddress;
import org.example.repository.OrderRepository;
import org.example.repository.PaymentRepository;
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

class JdbcPaymentRepositoryTest {

    private final PaymentRepository paymentRepository =
            new JdbcPaymentRepository(new org.example.infrastructure.persistence.EnvConnectionProvider());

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
    private String orderId;

    @BeforeEach
    void setUp() {
        String suffix = UUID.randomUUID().toString();

        userId = UUID.randomUUID().toString();
        categoryId = UUID.randomUUID().toString();
        productId = UUID.randomUUID().toString();
        orderId = UUID.randomUUID().toString();

        User user = new User(
                userId,
                "Payment Test User",
                new ContactInfo(
                        "payment-" + suffix + "@example.com",
                        null
                ),
                "test-password-hash",
                UserRole.CUSTOMER
        );

        userRepository.save(user);

        categoryRepository.save(new Category(
                categoryId,
                "Payment Test Category",
                "Category for payment repository tests"
        ));

        productRepository.save(new Product(
                productId,
                "Payment Test Product",
                "Product for payment repository tests",
                "Test Brand",
                Money.of("125.00"),
                categoryId,
                10
        ));

        orderRepository.save(createOrder());
    }

    @AfterEach
    void tearDown() {
        // Payments must be removed before their referenced orders.
        deletePaymentsByUserId(userId);

        deleteOrdersByUserId(userId);

        userRepository.deleteById(userId);

        // Products must be removed before their category.
        deleteProduct(productId);
        deleteCategory(categoryId);
    }

    @Test
    void shouldSaveAndFindPaymentWithTransactions() {
        Payment payment = new Payment(
                UUID.randomUUID().toString(),
                orderId,
                Money.of("250.00")
        );

        PaymentTransaction transaction = new PaymentTransaction(
                "TX-" + UUID.randomUUID(),
                Money.of("250.00")
        );

        payment.verifyTransaction(transaction);

        paymentRepository.save(payment);

        Payment saved = paymentRepository.findByOrderId(orderId)
                .orElseThrow();

        assertEquals(payment.getId(), saved.getId());
        assertEquals(orderId, saved.getOrderId());
        assertEquals(Money.of("250.00"), saved.getAmount());
        assertEquals(PaymentStatus.SUCCESSFUL, saved.getStatus());

        assertEquals(1, saved.getTransactions().size());

        PaymentTransaction savedTransaction =
                saved.getTransactions().get(0);

        assertEquals(
                transaction.getTransactionId(),
                savedTransaction.getTransactionId()
        );

        assertEquals(
                transaction.getAmount(),
                savedTransaction.getAmount()
        );

        assertEquals(
                transaction.getCreatedAt()
                        .plusNanos(500)
                        .truncatedTo(ChronoUnit.MICROS),
                savedTransaction.getCreatedAt()
        );
    }

    @Test
    void shouldUpdatePaymentStatusAndAddTransaction() {
        Payment payment = new Payment(
                UUID.randomUUID().toString(),
                orderId,
                Money.of("250.00")
        );

        paymentRepository.save(payment);

        PaymentTransaction transaction = new PaymentTransaction(
                "TX-" + UUID.randomUUID(),
                Money.of("250.00")
        );

        payment.verifyTransaction(transaction);
        paymentRepository.update(payment);

        Payment saved = paymentRepository.findByOrderId(orderId)
                .orElseThrow();

        assertEquals(PaymentStatus.SUCCESSFUL, saved.getStatus());
        assertEquals(1, saved.getTransactions().size());

        assertEquals(
                transaction.getTransactionId(),
                saved.getTransactions().get(0).getTransactionId()
        );
    }

    @Test
    void shouldReturnEmptyWhenPaymentDoesNotExist() {
        assertTrue(
                paymentRepository.findByOrderId(
                        UUID.randomUUID().toString()
                ).isEmpty()
        );
    }

    @Test
    void shouldRejectBlankOrderId() {
        assertThrows(
                ValidationException.class,
                () -> paymentRepository.findByOrderId(" ")
        );
    }

    @Test
    void shouldRejectNullPaymentWhenSaving() {
        assertThrows(
                ValidationException.class,
                () -> paymentRepository.save(null)
        );
    }

    @Test
    void shouldRejectNullPaymentWhenUpdating() {
        assertThrows(
                ValidationException.class,
                () -> paymentRepository.update(null)
        );
    }

    private Order createOrder() {
        return new Order(
                orderId,
                userId,
                List.of(
                        new OrderItem(
                                productId,
                                "Payment Test Product",
                                Money.of("125.00"),
                                2
                        )
                ),
                new ShippingAddress(
                        "Test Recipient",
                        "09123456789",
                        "Tehran",
                        "Tehran",
                        "Test Street",
                        "1234567890"
                ),
                LocalDateTime.now().minusDays(1),
                OrderStatus.PENDING
        );
    }

    private void deletePaymentsByUserId(String id) {
        String sql = """
                DELETE FROM payments
                WHERE order_id IN (
                    SELECT id FROM orders WHERE user_id = ?
                )
                """;

        try (Connection connection = DatabaseConnection.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, id);
            statement.executeUpdate();

        } catch (Exception e) {
            throw new IllegalStateException(
                    "Could not clean up test payments.", e);
        }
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
