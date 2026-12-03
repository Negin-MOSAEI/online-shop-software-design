package org.example.cli;

import org.example.service.UserService;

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
        boolean running = true;
        while (running) {
            printer.printTitle("Online Shop");
            printer.printMenuItem(1, "User Account & Addresses (US 1-7)");
            printer.printMenuItem(2, "Products & Reviews (US 8-12, 30-32)");
            printer.printMenuItem(3, "Categories (US 13-14)");
            printer.printMenuItem(4, "Shopping Cart (US 15-19)");
            printer.printMenuItem(5, "Checkout, Payment & Orders (US 20-27)");
            printer.printMenuItem(6, "Admin Panel: Inventory & Products (US 28-29, 33-35)");
            printer.printMenuItem(7, "Admin Panel: Order Management (US 36)");
            printer.printMenuItem(0, "Exit");

            try {
                switch (input.readInt("Choose: ")) {
                    case 1: userCli.showMenu(); break;
                    case 2: productCli.showMenu(); break;
                    case 3: categoryCli.showMenu(); break;
                    case 4: runAuthenticated(cartCli::showMenu); break;
                    case 5: runAuthenticated(orderCli::showMenu); break;
                    case 6: runAdmin(productCli::showAdminMenu); break;
                    case 7: runAdmin(orderCli::showAdminOrderMenu); break;
                    case 0: running = false; break;
                    default: printer.printError("Invalid option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
        printer.printMessage("Goodbye!");
    }

    private void runAuthenticated(Runnable action) {
        try {
            userService.getCurrentUser();
            action.run();
        } catch (RuntimeException e) {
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
