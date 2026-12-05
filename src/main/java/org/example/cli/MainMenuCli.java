package org.example.cli;

import org.example.service.UserService;
import org.example.model.exception.UnauthorizedException;

import java.util.List;

public class MainMenuCli {

    private final UserService userService;
    private final UserCli userCli;
    private final ProductCli productCli;
    private final CategoryCli categoryCli;
    private final CartCli cartCli;
    private final OrderCli orderCli;
    private final InputReader input;
    private final ConsolePrinter printer;

    public MainMenuCli(UserService userService, UserCli userCli,
                       ProductCli productCli, CategoryCli categoryCli,
                       CartCli cartCli, OrderCli orderCli,
                       InputReader input, ConsolePrinter printer) {
        this.userService = userService;
        this.userCli = userCli;
        this.productCli = productCli;
        this.categoryCli = categoryCli;
        this.cartCli = cartCli;
        this.orderCli = orderCli;
        this.input = input;
        this.printer = printer;
    }

    public void run() {
        List<MenuItem> menuItems = createMenuItems();

        while (true) {
            printer.printTitle("Online Shop");

            for (MenuItem item : menuItems) {
                printer.printMenuItem(item.number(), item.label());
            }

            try {
                int choice = input.readInt("Choose: ");

                if (choice == 0) {
                    break;
                }

                MenuItem selected = menuItems.stream()
                        .filter(item -> item.number() == choice)
                        .findFirst()
                        .orElse(null);

                if (selected == null) {
                    printer.printError("Invalid option.");
                    continue;
                }

                selected.action().run();

            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }

        printer.printMessage("Goodbye!");
    }

    private List<MenuItem> createMenuItems() {
        return List.of(
                new MenuItem(1, "User Account & Addresses (US 1-7)",
                        userCli::showMenu),

                new MenuItem(2, "Products & Reviews (US 8-12, 30-32)",
                        productCli::showMenu),

                new MenuItem(3, "Categories (US 13-14)",
                        categoryCli::showMenu),

                new MenuItem(4, "Shopping Cart (US 15-19)",
                        () -> runAuthenticated(cartCli::showMenu)),

                new MenuItem(5, "Checkout, Payment & Orders (US 20-27)",
                        () -> runAuthenticated(orderCli::showMenu)),

                new MenuItem(6, "Admin Panel: Inventory & Products (US 28-29, 33-35)",
                        () -> runAdmin(productCli::showAdminMenu)),

                new MenuItem(7, "Admin Panel: Order Management (US 36)",
                        () -> runAdmin(orderCli::showAdminOrderMenu))
        );
    }

    private void runAuthenticated(Runnable action) {
        try {
            userService.getCurrentUser();
            action.run();
        } catch (UnauthorizedException e) {
            printer.printError("Please log in first.");
        }
    }

    private void runAdmin(Runnable action) {
        try {
            userService.requireAdmin();
            action.run();
        } catch (RuntimeException e) {
            printer.printError(e.getMessage());
        }
    }
}