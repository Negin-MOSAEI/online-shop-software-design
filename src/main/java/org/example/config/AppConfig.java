package org.example.config;

import org.example.cli.*;
import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.infrastructure.persistence.EnvConnectionProvider;
import org.example.infrastructure.persistence.jdbc.*;
import org.example.infrastructure.id.UuidGenerator;
import org.example.infrastructure.payment.SimulatedPaymentGateway;
import org.example.infrastructure.bootstrap.DemoDataSeeder;
import org.example.repository.*;
import org.example.security.PasswordEncoder;
import org.example.security.PasswordHasher;
import org.example.service.*;
import org.example.service.port.IdGenerator;

public final class AppConfig {

    private AppConfig() {
        // Utility class: no instances.
    }

    public static MainMenuCli createMainMenu(
            InputReader input,
            ConsolePrinter printer
    ) {
        // Infrastructure dependencies
        ConnectionProvider connectionProvider =
                new EnvConnectionProvider();

        IdGenerator idGenerator = new UuidGenerator();
        PasswordEncoder passwordEncoder = new PasswordHasher();

        // Repositories: PostgreSQL is used by the real application.
        UserRepository userRepository =
                new JdbcUserRepository(connectionProvider);

        AddressRepository addressRepository =
                new JdbcAddressRepository(connectionProvider);

        OrderRepository orderRepository =
                new JdbcOrderRepository(connectionProvider);

        PaymentRepository paymentRepository =
                new JdbcPaymentRepository(connectionProvider);

        ProductRepository productRepository =
                new JdbcProductRepository(connectionProvider);

        JdbcReviewRepository reviewRepository =
                new JdbcReviewRepository(connectionProvider);

        JdbcStockChangeRepository stockChangeRepository =
                new JdbcStockChangeRepository(connectionProvider);

        JdbcProductInventoryRepository productInventoryRepository =
                new JdbcProductInventoryRepository(connectionProvider);

        JdbcReviewSubmissionRepository reviewSubmissionRepository =
                new JdbcReviewSubmissionRepository(connectionProvider);

        JdbcCartRepository cartRepository =
                new JdbcCartRepository(connectionProvider);

        // Core services
        UserService userService = new UserService(
                userRepository,
                addressRepository,
                passwordEncoder,
                idGenerator
        );

        CategoryService categoryService =
                new CategoryService(
                        new JdbcCategoryRepository(connectionProvider)
                );

        CatalogService catalogService =
                new CatalogService(categoryService, productRepository);

        AuthorizationPolicy authorizationPolicy =
                new AuthorizationPolicy();

        InventoryService inventoryService =
                new InventoryService(
                        productRepository,
                        stockChangeRepository,
                        authorizationPolicy
                );

        ReviewService reviewService =
                new ReviewService(
                        reviewRepository,
                        reviewSubmissionRepository,
                        orderRepository::hasUserPurchasedProduct,
                        catalogService,
                        idGenerator
                );

        ProductAdminService productAdminService =
                new ProductAdminService(
                        categoryService,
                        productRepository,
                        productInventoryRepository,
                        stockChangeRepository,
                        catalogService,
                        authorizationPolicy
                );

        CartService cartService =
                new CartService(
                        userService,
                        catalogService,
                        cartRepository,
                        idGenerator
                );

        OrderService orderService =
                new OrderService(
                        userService,
                        cartService,
                        catalogService,
                        new JdbcCheckoutRepository(connectionProvider),
                        orderRepository,
                        paymentRepository,
                        new JdbcPaymentConfirmationRepository(connectionProvider),
                        idGenerator,
                        new SimulatedPaymentGateway(idGenerator),
                        new JdbcCancellationRepository(connectionProvider)
                );

        // Seed demo data only when explicitly enabled.
        DemoDataSeeder.seedIfEnabled(
                userService,
                userRepository,
                addressRepository,
                categoryService,
                catalogService,
                productAdminService
        );

        // CLI components
        UserCli userCli =
                new UserCli(userService, input, printer);

        ProductCli productCli =
                new ProductCli(
                        catalogService,
                        inventoryService,
                        reviewService,
                        productAdminService,
                        userService,
                        orderService,
                        input,
                        printer
                );

        CategoryCli categoryCli =
                new CategoryCli(
                        categoryService,
                        catalogService,
                        input,
                        printer
                );

        CartCli cartCli =
                new CartCli(cartService, input, printer);

        OrderCli orderCli =
                new OrderCli(orderService, userService, input, printer);

        return new MainMenuCli(
                userService,
                userCli,
                productCli,
                categoryCli,
                cartCli,
                orderCli,
                input,
                printer
        );
    }
}
