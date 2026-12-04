package org.example.cli;

import org.example.model.entity.Product;
import org.example.model.entity.Review;
import org.example.model.entity.User;
import org.example.model.enums.ProductSortOption;
import org.example.model.vo.Money;
import org.example.model.vo.ProductFilter;
import org.example.model.vo.StockChange;
import org.example.service.OrderService;
import org.example.service.CatalogService;
import org.example.service.InventoryService;
import org.example.service.ReviewService;
import org.example.service.ProductAdminService;
import org.example.service.UserService;
import java.util.List;
import java.util.Map;

public class ProductCli {

    private final CatalogService catalogService;
    private final InventoryService inventoryService;
    private final ReviewService reviewService;
    private final ProductAdminService productAdminService;
    private final UserService userService;
    private final OrderService orderService;
    private final InputReader input;
    private final ConsolePrinter printer;

    public ProductCli(CatalogService catalogService,
                      InventoryService inventoryService,
                      ReviewService reviewService,
                      ProductAdminService productAdminService,
                      UserService userService,
                      OrderService orderService,
                      InputReader input,
                      ConsolePrinter printer) {
        this.catalogService = catalogService;
        this.inventoryService = inventoryService;
        this.reviewService = reviewService;
        this.productAdminService = productAdminService;
        this.userService = userService;
        this.orderService = orderService;
        this.input = input;
        this.printer = printer;
    }

    public void showMenu() {
        boolean running = true;
        while (running) {
            printer.printTitle("Products & Reviews");
            printer.printMenuItem(1, "View All Active Products");
            printer.printMenuItem(2, "View Product Details & Reviews");
            printer.printMenuItem(3, "Search Products");
            printer.printMenuItem(4, "Filter Products");
            printer.printMenuItem(5, "Sort Products");
            printer.printMenuItem(6, "Submit Review & Rating (Purchased Products)");
            printer.printMenuItem(7, "View Reviews of a Product");
            printer.printMenuItem(0, "Back");

            try {
                switch (input.readInt("Choose: ")) {
                    case 1: display(catalogService.getAllProducts()); break;
                    case 2: details(); break;
                    case 3: search(); break;
                    case 4: filter(); break;
                    case 5: sort(); break;
                    case 6: submitReview(); break;
                    case 7: viewReviews(); break;
                    case 0: running = false; break;
                    default: printer.printError("Invalid option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
    }

    public void showAdminMenu() {
        boolean running = true;
        while (running) {
            printer.printTitle("Admin Panel - Products & Inventory");
            printer.printMenuItem(1, "View All Inventory (US 28)");
            printer.printMenuItem(2, "Increase/Decrease Product Stock (US 29)");
            printer.printMenuItem(3, "View Stock Change History (US 29)");
            printer.printMenuItem(4, "Create New Product (US 33)");
            printer.printMenuItem(5, "Edit Product Details (US 34)");
            printer.printMenuItem(6, "Deactivate Product (US 35)");
            printer.printMenuItem(0, "Back");

            try {
                switch (input.readInt("Choose: ")) {
                    case 1: viewInventoryByAdmin(); break;
                    case 2: changeInventoryByAdmin(); break;
                    case 3: viewStockHistoryByAdmin(); break;
                    case 4: createProductByAdmin(); break;
                    case 5: updateProductByAdmin(); break;
                    case 6: deactivateProductByAdmin(); break;
                    case 0: running = false; break;
                    default: printer.printError("Invalid option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
    }

    private void details() {
        String productId = input.readLine("Product ID: ");
        Product product = catalogService.getProductById(productId);
        catalogService.recordProductView(product.getId());
        printer.printTitle("Product Details");
        printer.printMessage("ID: " + product.getId());
        printer.printMessage("Name: " + product.getName());
        printer.printMessage("Brand: " + product.getBrand());
        printer.printMessage("Category ID: " + product.getCategoryId());
        printer.printMessage("Description: " + product.getDescription());
        printer.printMessage("Price: " + product.getPrice());
        printer.printMessage("Stock: " + product.getStockQuantity());
        printer.printMessage("Average Rating: " + product.getAverageRating()
                + " (" + product.getReviewCount() + " reviews)");
        displayProductReviews(product.getId());
    }

    private void search() {
        List<Product> results = catalogService.searchProducts(input.readLine("Keyword: "));
        if (results.isEmpty()) {
            printer.printMessage("No matching products found.");
            return;
        }
        display(results);
    }

    private void filter() {
        String category = input.readLine("Category ID (blank for any): ");
        String keyword = input.readLine("Keyword (blank for any): ");
        String brand = input.readLine("Brand (blank for any): ");
        String min = input.readLine("Min price (blank for any): ");
        String max = input.readLine("Max price (blank for any): ");
        String minRating = input.readLine("Min rating 1-5 (blank for any): ");
        String maxRating = input.readLine("Max rating 1-5 (blank for any): ");
        String onlyAvailable = input.readLine("Only in-stock products? (y/n, blank for any): ");

        Boolean inStockOnly = null;
        if ("y".equalsIgnoreCase(onlyAvailable) || "yes".equalsIgnoreCase(onlyAvailable)) {
            inStockOnly = true;
        }

        ProductFilter filter = new ProductFilter(
                category,
                keyword,
                brand,
                min.isBlank() ? null : Money.of(min),
                max.isBlank() ? null : Money.of(max),
                minRating.isBlank() ? null : Double.valueOf(minRating),
                maxRating.isBlank() ? null : Double.valueOf(maxRating),
                inStockOnly);

        display(catalogService.filterProducts(filter));
    }

    private void sort() {
        for (ProductSortOption option : ProductSortOption.values()) {
            printer.printMenuItem(option.getChoice(), option.getLabel());
        }

        ProductSortOption option =
                ProductSortOption.fromChoice(input.readInt("Sort option: "));

        display(catalogService.sortProducts(
                catalogService.getAllProducts(), option));
    }

    private void submitReview() {
        if (userService == null || orderService == null) {
            printer.printError("Review service dependencies are not configured.");
            return;
        }
        User user = userService.getCurrentUser();
        String productId = input.readLine("Product ID: ");
        int rating = input.readInt("Rating (1 to 5): ");
        String comment = input.readLine("Review comment: ");

        reviewService.addReview(user, productId, rating, comment);
        printer.printSuccess("Your review and rating have been submitted.");
    }

    private void viewReviews() {
        String productId = input.readLine("Product ID: ");
        displayProductReviews(productId);
    }

    private void displayProductReviews(String productId) {
        List<Review> reviews = reviewService.getProductReviews(productId);
        printer.printTitle("Customer Reviews");
        if (reviews.isEmpty()) {
            printer.printMessage("No reviews submitted for this product yet.");
            return;
        }
        Map<String, User> authors = Map.of();

        if (userService != null) {
            List<String> userIds = reviews.stream()
                    .map(Review::getUserId)
                    .filter(userId -> userId != null && !userId.isBlank())
                    .distinct()
                    .toList();

            try {
                authors = userService.findByIds(userIds);
            } catch (RuntimeException ignored) {
                // Reviews remain visible even if author lookup fails.
            }
        }

        for (Review review : reviews) {
            User author = review.getUserId() == null
                    ? null
                    : authors.get(review.getUserId());

            String authorName = author == null
                    ? "Customer"
                    : author.getFullName();

            printer.printSeparator();
            printer.printMessage("Reviewer: " + authorName
                    + " | Rating: " + review.getContent().getRating() + "/5"
                    + " | Date: " + review.getCreatedAt().toLocalDate());
            printer.printMessage("Comment: " + review.getContent().getComment());
        }
    }

    private void viewInventoryByAdmin() {
        User admin = requireAdminUser();
        List<Product> inventory = inventoryService.viewInventory(admin);
        printer.printTitle("Store Inventory");
        if (inventory.isEmpty()) {
            printer.printMessage("No products in inventory.");
            return;
        }
        for (Product p : inventory) {
            printer.printMessage(p.getId()
                    + " | " + p.getName()
                    + " | Stock: " + p.getStockQuantity()
                    + " | Price: " + p.getPrice()
                    + " | Active: " + p.isActive());
        }
    }

    private void changeInventoryByAdmin() {
        User admin = requireAdminUser();
        String productId = input.readLine("Product ID: ");
        int delta = input.readInt("Stock delta (positive to add, negative to deduct): ");
        String reason = input.readLine("Reason for stock change: ");
        StockChange change = inventoryService.changeInventory(admin, productId, delta, reason);
        Product updated = catalogService.getProductByIdIncludingInactive(productId);
        printer.printSuccess("Stock updated. Change: " + change.getQuantityChange()
                + " | New Stock: " + updated.getStockQuantity());
    }

    private void viewStockHistoryByAdmin() {
        User admin = requireAdminUser();
        String productId = input.readLine("Product ID: ");
        List<StockChange> history = inventoryService.getStockHistory(admin, productId);
        printer.printTitle("Stock Change History for " + productId);
        if (history.isEmpty()) {
            printer.printMessage("No stock changes recorded.");
            return;
        }
        for (StockChange sc : history) {
            printer.printMessage(sc.getCreatedAt()
                    + " | Delta: " + sc.getQuantityChange()
                    + " | Reason: " + sc.getReason());
        }
    }

    private void createProductByAdmin() {
        User admin = requireAdminUser();
        String id = input.readLine("New Product ID: ");
        String name = input.readLine("Product Name: ");
        String description = input.readLine("Description: ");
        String brand = input.readLine("Brand: ");
        Money price = Money.of(input.readLine("Price: "));
        String categoryId = input.readLine("Category ID: ");
        int stock = input.readInt("Initial Stock Quantity: ");

        Product created = productAdminService.createProductByAdmin(
                admin, id, name, description, brand, price, categoryId, stock);
        printer.printSuccess("Product created: " + created.getId() + " - " + created.getName());
    }

    private void updateProductByAdmin() {
        User admin = requireAdminUser();
        String id = input.readLine("Product ID to edit: ");
        String name = input.readLine("New Name: ");
        String description = input.readLine("New Description: ");
        String brand = input.readLine("New Brand: ");
        Money price = Money.of(input.readLine("New Price: "));
        String categoryId = input.readLine("New Category ID: ");
        String stockInput = input.readLine("New Stock Quantity (blank to keep current): ");
        Integer newStock = stockInput.isBlank() ? null : Integer.valueOf(stockInput);

        productAdminService.updateProductByAdmin(
                admin, id, name, description, brand, price, categoryId, newStock);
        printer.printSuccess("Product updated successfully.");
    }

    private void deactivateProductByAdmin() {
        User admin = requireAdminUser();
        String id = input.readLine("Product ID to deactivate: ");
        productAdminService.deactivateProductByAdmin(admin, id);
        printer.printSuccess("Product deactivated and hidden from active catalog.");
    }

    private User requireAdminUser() {
        if (userService == null) {
            throw new IllegalStateException("UserService is not configured.");
        }
        return userService.requireAdmin();
    }

    private void display(List<Product> products) {
        printer.printTitle("Product List");
        if (products.isEmpty()) {
            printer.printMessage("No products found.");
            return;
        }
        for (Product product : products) {
            printer.printSeparator();
            printer.printMessage(product.getId()
                    + " | " + product.getName()
                    + " | " + product.getBrand()
                    + " | " + product.getPrice()
                    + " | stock=" + product.getStockQuantity()
                    + " | rating=" + product.getAverageRating());
        }
    }
}

