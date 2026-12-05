package org.example.cli;

import org.example.model.entity.Category;
import org.example.model.entity.Product;
import org.example.service.CategoryService;
import org.example.service.CatalogService;
import java.util.List;

public class CategoryCli {

    private final CategoryService categoryService;
    private final CatalogService catalogService;
    private final InputReader input;
    private final ConsolePrinter printer;

    public CategoryCli(CategoryService categories, CatalogService products,
                       InputReader input, ConsolePrinter printer) {
        this.categoryService = categories;
        this.catalogService = products;
        this.input = input;
        this.printer = printer;
    }

    public void showMenu() {
        boolean running = true;
        while (running) {
            printer.printTitle("Categories");
            printer.printMenuItem(1, "View Categories");
            printer.printMenuItem(2, "View Category Products");
            printer.printMenuItem(0, "Back");

            try {
                switch (input.readInt("Choose: ")) {
                    case 1: displayCategories(categoryService.getAllCategories()); break;
                    case 2: displayProducts(catalogService.getProductsByCategory(
                                input.readLine("Category ID: "))); break;
                    case 0: running = false; break;
                    default: printer.printError("Invalid option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
    }

    private void displayCategories(List<Category> categories) {
        if (categories.isEmpty()) {
            printer.printMessage("No categories found.");
            return;
        }
        for (Category category : categories) {
            printer.printMessage(category.getId() + " | " + category.getName());
        }
    }

    private void displayProducts(List<Product> products) {
        if (products.isEmpty()) {
            printer.printMessage("No products found.");
            return;
        }
        for (Product product : products) {
            printer.printMessage(product.getId()
                    + " | " + product.getName()
                    + " | " + product.getPrice());
        }
    }
}
