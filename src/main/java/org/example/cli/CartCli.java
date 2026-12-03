package org.example.cli;

import org.example.model.vo.CartItem;
import org.example.service.CartService;
import java.util.List;

public class CartCli {

    private final CartService cartService;
    private final InputReader input;
    private final ConsolePrinter printer;

    public CartCli(CartService service, InputReader input, ConsolePrinter printer) {
        this.cartService = service;
        this.input = input;
        this.printer = printer;
    }

    public void showMenu() {
        boolean running = true;
        while (running) {
            printer.printTitle("Shopping Cart");
            printer.printMenuItem(1, "View Cart");
            printer.printMenuItem(2, "Add Product");
            printer.printMenuItem(3, "Change Quantity");
            printer.printMenuItem(4, "Remove Product");
            printer.printMenuItem(5, "Clear Cart");
            printer.printMenuItem(0, "Back");

            try {
                switch (input.readInt("Choose: ")) {
                    case 1: viewCart(); break;
                    case 2: addProduct(); break;
                    case 3: updateQuantity(); break;
                    case 4:
                        cartService.removeProduct(input.readLine("Product ID: "));
                        printer.printSuccess("Removed.");
                        break;
                    case 5:
                        cartService.clearCart();
                        printer.printSuccess("Cart cleared.");
                        break;
                    case 0: running = false; break;
                    default: printer.printError("Invalid option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
    }

    private void viewCart() {
        List<CartItem> items = cartService.getCartItems();
        if (items.isEmpty()) {
            printer.printMessage("Your cart is empty.");
            return;
        }
        for (CartItem item : items) {
            printer.printMessage(item.getProductId() + " | quantity=" + item.getQuantity());
        }
        printer.printMessage("Distinct products: " + cartService.getCartItemCount());
        printer.printMessage("Total quantity: " + cartService.getTotalQuantity());
        printer.printMessage("Subtotal: " + cartService.calculateCartTotal());
    }

    private void addProduct() {
        cartService.addProduct(
                input.readLine("Product ID: "),
                input.readInt("Quantity: "));
        printer.printSuccess("Product added.");
    }

    private void updateQuantity() {
        cartService.updateProductQuantity(
                input.readLine("Product ID: "),
                input.readInt("New quantity: "));
        printer.printSuccess("Quantity updated.");
    }
}
