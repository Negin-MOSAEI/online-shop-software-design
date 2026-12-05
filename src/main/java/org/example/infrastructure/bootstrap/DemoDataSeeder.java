package org.example.infrastructure.bootstrap;

import org.example.model.entity.Category;
import org.example.model.entity.Product;
import org.example.model.enums.UserRole;
import org.example.model.vo.Address;
import org.example.model.vo.Money;
import org.example.repository.AddressRepository;
import org.example.repository.UserRepository;
import org.example.service.CategoryService;
import org.example.service.CatalogService;
import org.example.service.ProductAdminService;
import org.example.service.UserService;

/**
 * Creates optional demo data.
 * Demo accounts are created only when explicitly enabled through environment variables.
 */
public final class DemoDataSeeder {

    private DemoDataSeeder() {
    }

    public static void seedIfEnabled(
            UserService userService,
            UserRepository userRepository,
            AddressRepository addressRepository,
            CategoryService categoryService,
            CatalogService catalogService,
            ProductAdminService productAdminService
    ) {
        if (!Boolean.parseBoolean(System.getenv("SEED_DEMO_DATA"))) {
            return;
        }

        String adminPassword = requiredEnvironmentVariable(
                "DEMO_ADMIN_PASSWORD");
        String customerPassword = requiredEnvironmentVariable(
                "DEMO_CUSTOMER_PASSWORD");

        if (!userRepository.existsByEmail("admin@shop.com")) {
            userService.registerWithRole(
                    "Store Admin", "admin@shop.com",
                    "09120000000", adminPassword, UserRole.ADMIN);
        }

        if (!userRepository.existsByEmail("ali@example.com")) {
            userService.registerWithRole(
                    "Ali Ahmadi", "ali@example.com",
                    "09121111111", customerPassword, UserRole.CUSTOMER);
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

        if (catalogService.findProductById("P-101").isEmpty()) {
            productAdminService.addProduct(new Product(
                    "P-101", "MacBook Air M3",
                    "13-inch Apple Silicon laptop, 16GB RAM",
                    "Apple", Money.of("1250.00"), "CAT-1", 10));
        }

        if (catalogService.findProductById("P-102").isEmpty()) {
            productAdminService.addProduct(new Product(
                    "P-102", "ThinkPad X1 Carbon",
                    "Business ultrabook, Intel Core Ultra 7",
                    "Lenovo", Money.of("1400.00"), "CAT-1", 5));
        }

        if (catalogService.findProductById("P-201").isEmpty()) {
            productAdminService.addProduct(new Product(
                    "P-201", "Galaxy S24 Ultra",
                    "Flagship smartphone with S-Pen, 256GB",
                    "Samsung", Money.of("1100.00"), "CAT-2", 15));
        }

        if (catalogService.findProductById("P-301").isEmpty()) {
            productAdminService.addProduct(new Product(
                    "P-301", "WH-1000XM5",
                    "Wireless noise-canceling headphones",
                    "Sony", Money.of("350.00"), "CAT-3", 20));
        }
    }

    private static String requiredEnvironmentVariable(String name) {
        String value = System.getenv(name);

        if (value == null || value.isBlank()) {
            throw new IllegalStateException(
                    name + " environment variable is required when demo seeding is enabled.");
        }

        return value;
    }
}
