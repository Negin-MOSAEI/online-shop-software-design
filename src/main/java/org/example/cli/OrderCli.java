package org.example.cli;

import org.example.model.entity.Order;
import org.example.model.entity.Payment;
import org.example.model.enums.OrderStatus;
import org.example.model.vo.Address;
import org.example.model.vo.Money;
import org.example.model.vo.OrderItem;
import org.example.service.OrderService;
import org.example.service.UserService;
import java.util.List;

public class OrderCli {

    private final OrderService orderService;
    private final UserService userService;
    private final InputReader input;
    private final ConsolePrinter printer;

    public OrderCli(OrderService service, UserService userService,
                    InputReader input, ConsolePrinter printer) {
        this.orderService = service;
        this.userService = userService;
        this.input = input;
        this.printer = printer;
    }

    public OrderCli(OrderService service, ConsolePrinter printer) {
        this(service, null, null, printer);
    }

    public void showMenu() {
        boolean running = true;
        while (running) {
            printer.printTitle("Orders & Checkout");
            printer.printMenuItem(1, "Preview Checkout & Final Amount (US 20, 22)");
            printer.printMenuItem(2, "Select Shipping Address & Place Order (US 20, 21, 22)");
            printer.printMenuItem(3, "Pay Order via Payment Gateway (US 23, 25)");
            printer.printMenuItem(4, "Simulate Failed Payment (US 24)");
            printer.printMenuItem(5, "View My Order History (US 26)");
            printer.printMenuItem(6, "View Order Details (US 27)");
            printer.printMenuItem(0, "Back");

            try {
                switch (input.readInt("Choose: ")) {
                    case 1: startCheckout(); break;
                    case 2: placeOrder(); break;
                    case 3: payOrder(); break;
                    case 4: simulateFailedPayment(); break;
                    case 5: viewMyOrders(); break;
                    case 6: viewOrderDetails(); break;
                    case 0: running = false; break;
                    default: printer.printError("Invalid option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
    }

    public void showAdminOrderMenu() {
        boolean running = true;
        while (running) {
            printer.printTitle("Admin Panel - Order Management (US 36)");
            printer.printMenuItem(1, "View All Orders");
            printer.printMenuItem(2, "Filter Orders by Status");
            printer.printMenuItem(3, "Update Order Status");
            printer.printMenuItem(0, "Back");

            try {
                switch (input.readInt("Choose: ")) {
                    case 1: displayAdminOrders(orderService.getAllOrdersForAdmin(null)); break;
                    case 2: filterAdminOrders(); break;
                    case 3: updateOrderStatusByAdmin(); break;
                    case 0: running = false; break;
                    default: printer.printError("Invalid option.");
                }
            } catch (RuntimeException e) {
                printer.printError(e.getMessage());
            }
        }
    }

    public void startCheckout() {
        try {
            printer.printTitle("Checkout Summary");
            Money finalTotal = orderService.startCheckout();
            printer.printMessage("System-calculated final payable amount: " + finalTotal);
            printer.printMessage("Checkout eligibility confirmed.");
        } catch (RuntimeException e) {
            printer.printError(e.getMessage());
        }
    }

    private void placeOrder() {
        Money finalTotal = orderService.startCheckout();
        printer.printMessage("Final Order Total: " + finalTotal);

        if (userService != null) {
            List<Address> addresses = userService.getCurrentUser().getAddresses();
            if (addresses.isEmpty()) {
                printer.printError("You have no saved addresses. Please add an address in User Account -> Manage Addresses first.");
                return;
            }
            printer.printMessage("Your Saved Addresses:");
            for (Address addr : addresses) {
                printer.printMessage(" - ID: " + addr.getId()
                        + " | " + addr.getTitle()
                        + " | " + addr.getCity() + ", " + addr.getStreet()
                        + " | default=" + addr.isDefaultAddress());
            }
        }

        String addressId = input.readLine("Enter Shipping Address ID (leave blank for default): ");
        Order order = orderService.placeOrder(addressId);
        printer.printSuccess("Order registered! Order ID: " + order.getId()
                + " | Final Amount: " + order.getTotalAmount()
                + " | Status: " + order.getStatus());
    }

    private void payOrder() {
        String orderId = input.readLine("Order ID to pay: ");
        Order order = orderService.getUserOrderDetails(orderId);
        printer.printMessage("Payable Amount (locked by system): " + order.getTotalAmount());
        Payment payment = orderService.payOrder(orderId);
        Order updatedOrder = orderService.getUserOrderDetails(orderId);
        printer.printSuccess("Payment verified! Payment Status: " + payment.getStatus()
                + " | Order Status: " + updatedOrder.getStatus());
    }

    private void simulateFailedPayment() {
        String orderId = input.readLine("Order ID: ");
        Payment payment = orderService.recordFailedPayment(orderId);
        Order order = orderService.getUserOrderDetails(orderId);
        printer.printError("Payment failed! Payment Status: " + payment.getStatus()
                + " | Order Status remains: " + order.getStatus()
                + " (You can retry payment from option 3).");
    }

    private void viewMyOrders() {
        List<Order> orders = orderService.getUserOrders();
        printer.printTitle("My Orders");
        if (orders.isEmpty()) {
            printer.printMessage("You have no orders yet.");
            return;
        }
        for (Order order : orders) {
            Payment payment = orderService.getPaymentByOrderId(order.getId());
            printer.printSeparator();
            printer.printMessage("Order ID: " + order.getId()
                    + " | Date: " + order.getCreatedAt().toLocalDate()
                    + " | Total: " + order.getTotalAmount()
                    + " | Order Status: " + order.getStatus()
                    + " | Payment Status: " + payment.getStatus());
        }
    }

    private void viewOrderDetails() {
        String orderId = input.readLine("Order ID: ");
        Order order = orderService.getUserOrderDetails(orderId);
        Payment payment = orderService.getPaymentByOrderId(order.getId());
        printer.printTitle("Order Details: " + order.getId());
        printer.printMessage("Order Status: " + order.getStatus());
        printer.printMessage("Payment Status: " + payment.getStatus());
        printer.printMessage("Shipping Address: " + order.getShippingAddress());
        printer.printMessage("Items:");
        for (OrderItem item : order.getItems()) {
            printer.printMessage(" * " + item.getProductId()
                    + " - " + item.getProductName()
                    + " | Qty: " + item.getQuantity()
                    + " | Unit Price: " + item.getUnitPrice()
                    + " | Subtotal: " + item.getSubtotal());
        }
        printer.printMessage("Total Amount: " + order.getTotalAmount());
    }

    private void filterAdminOrders() {
        OrderStatus status = readOrderStatus();
        displayAdminOrders(orderService.getAllOrdersForAdmin(status));
    }

    private void updateOrderStatusByAdmin() {
        String orderId = input.readLine("Order ID: ");
        OrderStatus newStatus = readOrderStatus();
        orderService.updateOrderStatusByAdmin(orderId, newStatus);
        printer.printSuccess("Order status updated to " + newStatus);
    }

    private OrderStatus readOrderStatus() {
        printer.printMenuItem(1, "PENDING");
        printer.printMenuItem(2, "CONFIRMED");
        printer.printMenuItem(3, "PROCESSING");
        printer.printMenuItem(4, "SHIPPED");
        printer.printMenuItem(5, "DELIVERED");
        printer.printMenuItem(6, "CANCELLED");
        switch (input.readInt("Select Status: ")) {
            case 1: return OrderStatus.PENDING;
            case 2: return OrderStatus.CONFIRMED;
            case 3: return OrderStatus.PROCESSING;
            case 4: return OrderStatus.SHIPPED;
            case 5: return OrderStatus.DELIVERED;
            case 6: return OrderStatus.CANCELLED;
            default: throw new IllegalArgumentException("Invalid status option.");
        }
    }

    private void displayAdminOrders(List<Order> orders) {
        printer.printTitle("Store Orders (Admin View)");
        if (orders.isEmpty()) {
            printer.printMessage("No orders found.");
            return;
        }
        for (Order o : orders) {
            Payment payment = orderService.getPaymentByOrderId(o.getId());
            printer.printSeparator();
            // Sensitive payment gateway tokens/details are intentionally omitted per US 36
            printer.printMessage("Order ID: " + o.getId()
                    + " | User ID: " + o.getUserId()
                    + " | Total: " + o.getTotalAmount()
                    + " | Order Status: " + o.getStatus()
                    + " | Payment Status: " + payment.getStatus());
        }
    }
}
