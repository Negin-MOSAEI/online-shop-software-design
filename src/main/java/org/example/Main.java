package org.example;

import org.example.cli.*;
import org.example.infrastructure.persistence.jdbc.JdbcAddressRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCategoryRepository;
import org.example.infrastructure.persistence.jdbc.JdbcProductRepository;
import org.example.infrastructure.persistence.jdbc.JdbcUserRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCartRepository;
import org.example.infrastructure.persistence.jdbc.JdbcOrderRepository;
import org.example.infrastructure.persistence.jdbc.JdbcPaymentRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCheckoutRepository;
import org.example.infrastructure.persistence.jdbc.JdbcPaymentConfirmationRepository;
import org.example.infrastructure.persistence.jdbc.JdbcCancellationRepository;
import org.example.model.entity.Category;
import org.example.model.entity.Product;
import org.example.model.enums.UserRole;
import org.example.model.vo.Address;
import org.example.model.vo.Money;
import org.example.repository.AddressRepository;
import org.example.repository.OrderRepository;
import org.example.repository.PaymentRepository;
import org.example.repository.UserRepository;
import org.example.service.*;

import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        InputReader input = new InputReader(scanner);
        ConsolePrinter printer = new ConsolePrinter();
        org.example.infrastructure.persistence.ConnectionProvider connectionProvider =
                new org.example.infrastructure.persistence.EnvConnectionProvider();

        UserRepository userRepository = new JdbcUserRepository(connectionProvider);
        AddressRepository addressRepository = new JdbcAddressRepository(connectionProvider);
        OrderRepository orderRepository = new JdbcOrderRepository(connectionProvider);
        PaymentRepository paymentRepository = new JdbcPaymentRepository(connectionProvider);

        org.example.service.port.IdGenerator idGenerator =
                new org.example.infrastructure.id.UuidGenerator();

        org.example.security.PasswordEncoder passwordEncoder =
                new org.example.security.PasswordHasher();

        UserService userService = new UserService(
                userRepository,
                addressRepository,
                passwordEncoder,
                idGenerator
        );

        CategoryService categoryService =
                new CategoryService(new JdbcCategoryRepository(connectionProvider));

        JdbcProductRepository productRepository = new JdbcProductRepository(connectionProvider);
        org.example.infrastructure.persistence.jdbc.JdbcReviewRepository reviewRepository =
                new org.example.infrastructure.persistence.jdbc.JdbcReviewRepository(connectionProvider);
        org.example.infrastructure.persistence.jdbc.JdbcStockChangeRepository stockChangeRepository =
                new org.example.infrastructure.persistence.jdbc.JdbcStockChangeRepository(connectionProvider);
        org.example.infrastructure.persistence.jdbc.JdbcProductInventoryRepository productInventoryRepository =
                new org.example.infrastructure.persistence.jdbc.JdbcProductInventoryRepository(connectionProvider);
        org.example.infrastructure.persistence.jdbc.JdbcReviewSubmissionRepository reviewSubmissionRepository =
                new org.example.infrastructure.persistence.jdbc.JdbcReviewSubmissionRepository(connectionProvider);

        CatalogService catalogService = new CatalogService(
                categoryService,
                productRepository
        );

        AuthorizationPolicy authorizationPolicy = new AuthorizationPolicy();

        InventoryService inventoryService = new InventoryService(
                productRepository,
                stockChangeRepository,
                authorizationPolicy
        );

        ReviewService reviewService = new ReviewService(
                reviewRepository,
                reviewSubmissionRepository,
                orderRepository::hasUserPurchasedProduct,
                catalogService,
                idGenerator
        );

        ProductAdminService productAdminService = new ProductAdminService(
                categoryService,
                productRepository,
                productInventoryRepository,
                stockChangeRepository,
                catalogService,
                authorizationPolicy
        );

        CartService cartService = new CartService(
                userService,
                catalogService,
                new JdbcCartRepository(connectionProvider),
                idGenerator
        );

        OrderService orderService = new OrderService(
                userService,
                cartService,
                catalogService,
                new JdbcCheckoutRepository(connectionProvider),
                orderRepository,
                paymentRepository,
                new JdbcPaymentConfirmationRepository(connectionProvider),
                idGenerator,
                new org.example.infrastructure.payment.SimulatedPaymentGateway(idGenerator),
                new JdbcCancellationRepository(connectionProvider)
        );

        org.example.infrastructure.bootstrap.DemoDataSeeder.seedIfEnabled(
                userService,
                userRepository,
                addressRepository,
                categoryService,
                catalogService,
                productAdminService
        );

        UserCli userCli = new UserCli(userService, input, printer);

        ProductCli productCli = new ProductCli(
                catalogService,
                inventoryService,
                reviewService,
                productAdminService,
                userService,
                orderService,
                input,
                printer
        );

        CategoryCli categoryCli = new CategoryCli(
                categoryService, catalogService, input, printer);

        CartCli cartCli = new CartCli(cartService, input, printer);

        OrderCli orderCli = new OrderCli(
                orderService, userService, input, printer);

        MainMenuCli menu = new MainMenuCli(
                userService, userCli, productCli,
                categoryCli, cartCli, orderCli, input, printer);

        try {
            menu.run();
        } finally {
            input.close();
        }
    }

}








