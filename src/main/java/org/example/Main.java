package org.example;

import org.example.cli.*;
import org.example.model.entity.Category;
import org.example.model.entity.Product;
import org.example.model.enums.UserRole;
import org.example.model.vo.Address;
import org.example.model.vo.Money;
import org.example.service.*;
import java.util.Scanner;

public class Main {

    public static void main(String[] args) {
        Scanner scanner = new Scanner(System.in);
        InputReader input = new InputReader(scanner);
        ConsolePrinter printer = new ConsolePrinter();

        UserService userService = new UserService();
        CategoryService categoryService = new CategoryService();
        ProductService productService = new ProductService(categoryService);
        CartService cartService = new CartService(userService, productService);
        OrderService orderService = new OrderService(userService, cartService, productService);

        seedInitialData(userService, categoryService, productService);

        UserCli userCli = new UserCli(userService, input, printer);
        ProductCli productCli = new ProductCli(productService, userService, orderService, input, printer);
        CategoryCli categoryCli = new CategoryCli(categoryService, productService, input, printer);
        CartCli cartCli = new CartCli(cartService, input, printer);
        OrderCli orderCli = new OrderCli(orderService, userService, input, printer);

        MainMenuCli menu = new MainMenuCli(
                userService, userCli, productCli, categoryCli,
                cartCli, orderCli, input, printer);

        try {
            menu.run();
        } finally {
            input.close();
        }
    }

    private static void seedInitialData(UserService userService,
                                        CategoryService categoryService,
                                        ProductService productService) {
        // Default Admin: admin@shop.com / admin1234
        userService.registerWithRole("Store Admin", "admin@shop.com", "09120000000", "admin1234", UserRole.ADMIN);

        // Default Customer: ali@example.com / customer123
        userService.registerWithRole("Ali Ahmadi", "ali@example.com", "09121111111", "customer123", UserRole.CUSTOMER);
        userService.findByEmail("ali@example.com").addAddress(new Address(
                "ADDR-1", "Home", "Ali Ahmadi", "Tehran", "Tehran",
                "Valiasr St, No 20", "1234567890", "09121111111", true));

        // Sample Categories
        categoryService.addCategory(new Category("CAT-1", "Laptops", "Portable computers and ultrabooks"));
        categoryService.addCategory(new Category("CAT-2", "Smartphones", "Mobile phones and accessories"));
        categoryService.addCategory(new Category("CAT-3", "Audio", "Headphones and speakers"));

        // Sample Products
        productService.addProduct(new Product(
                "P-101", "MacBook Air M3", "13-inch Apple Silicon laptop, 16GB RAM",
                "Apple", Money.of("1250.00"), "CAT-1", 10));
        productService.addProduct(new Product(
                "P-102", "ThinkPad X1 Carbon", "Business ultrabook, Intel Core Ultra 7",
                "Lenovo", Money.of("1400.00"), "CAT-1", 5));
        productService.addProduct(new Product(
                "P-201", "Galaxy S24 Ultra", "Flagship smartphone with S-Pen, 256GB",
                "Samsung", Money.of("1100.00"), "CAT-2", 15));
        productService.addProduct(new Product(
                "P-301", "WH-1000XM5", "Wireless noise-canceling headphones",
                "Sony", Money.of("350.00"), "CAT-3", 20));
    }
}
