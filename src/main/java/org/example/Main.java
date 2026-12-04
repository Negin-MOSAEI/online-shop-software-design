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

        ProductService productService = new ProductService(
                categoryService,
                new JdbcProductRepository(connectionProvider),
                new org.example.infrastructure.persistence.jdbc.JdbcReviewRepository(connectionProvider),
                new org.example.infrastructure.persistence.jdbc.JdbcStockChangeRepository(connectionProvider),
                new org.example.infrastructure.persistence.jdbc.JdbcProductInventoryRepository(connectionProvider),
                new org.example.infrastructure.persistence.jdbc.JdbcReviewSubmissionRepository(connectionProvider),
                orderRepository::hasUserPurchasedProduct,
                idGenerator
        );

        CartService cartService = new CartService(
                userService,
                productService,
                new JdbcCartRepository(connectionProvider),
                idGenerator
        );

        OrderService orderService = new OrderService(
                userService,
                cartService,
                productService,
                new JdbcCheckoutRepository(connectionProvider),
                orderRepository,
                paymentRepository,
                new JdbcPaymentConfirmationRepository(connectionProvider),
                idGenerator
        );

        seedInitialData(
                userService,
                userRepository,
                addressRepository,
                categoryService,
                productService
        );

        UserCli userCli = new UserCli(userService, input, printer);

        ProductCli productCli = new ProductCli(
                productService, userService, orderService, input, printer);

        CategoryCli categoryCli = new CategoryCli(
                categoryService, productService, input, printer);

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

    private static void seedInitialData(
            UserService userService,
            UserRepository userRepository,
            AddressRepository addressRepository,
            CategoryService categoryService,
            ProductService productService
    ) {
        if (!userRepository.existsByEmail("admin@shop.com")) {
            userService.registerWithRole(
                    "Store Admin", "admin@shop.com",
                    "09120000000", "admin1234", UserRole.ADMIN);
        }

        if (!userRepository.existsByEmail("ali@example.com")) {
            userService.registerWithRole(
                    "Ali Ahmadi", "ali@example.com",
                    "09121111111", "customer123", UserRole.CUSTOMER);
        }

        var customer = userRepository.findByEmail("ali@example.com")
                .orElseThrow(() -> new IllegalStateException(
                        "Default customer could not be created."));

        boolean addressExists = addressRepository
                .findByUserId(customer.getId())
                .stream()
                .anyMatch(address -> address.getId().equals("ADDR-1"));

        if (!addressExists) {
            addressRepository.save(customer.getId(), new Address(
                    "ADDR-1", "Home", "Ali Ahmadi",
                    "Tehran", "Tehran", "Valiasr St, No 20",
                    "1234567890", "09121111111", true));
        }

        if (categoryService.findCategoryById("CAT-1").isEmpty()) {
            categoryService.addCategory(new Category(
                    "CAT-1", "Laptops",
                    "Portable computers and ultrabooks"));
        }

        if (categoryService.findCategoryById("CAT-2").isEmpty()) {
            categoryService.addCategory(new Category(
                    "CAT-2", "Smartphones",
                    "Mobile phones and accessories"));
        }

        if (categoryService.findCategoryById("CAT-3").isEmpty()) {
            categoryService.addCategory(new Category(
                    "CAT-3", "Audio",
                    "Headphones and speakers"));
        }

        if (productService.findProductById("P-101").isEmpty()) {
            productService.addProduct(new Product(
                    "P-101", "MacBook Air M3",
                    "13-inch Apple Silicon laptop, 16GB RAM",
                    "Apple", Money.of("1250.00"), "CAT-1", 10));
        }

        if (productService.findProductById("P-102").isEmpty()) {
            productService.addProduct(new Product(
                    "P-102", "ThinkPad X1 Carbon",
                    "Business ultrabook, Intel Core Ultra 7",
                    "Lenovo", Money.of("1400.00"), "CAT-1", 5));
        }

        if (productService.findProductById("P-201").isEmpty()) {
            productService.addProduct(new Product(
                    "P-201", "Galaxy S24 Ultra",
                    "Flagship smartphone with S-Pen, 256GB",
                    "Samsung", Money.of("1100.00"), "CAT-2", 15));
        }

        if (productService.findProductById("P-301").isEmpty()) {
            productService.addProduct(new Product(
                    "P-301", "WH-1000XM5",
                    "Wireless noise-canceling headphones",
                    "Sony", Money.of("350.00"), "CAT-3", 20));
        }
    }
}






