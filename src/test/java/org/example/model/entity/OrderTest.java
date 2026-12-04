package org.example.model.entity;

import org.example.model.enums.OrderStatus;
import org.example.model.exception.DomainException;
import org.example.model.vo.Money;
import org.example.model.vo.OrderItem;
import org.example.model.vo.ShippingAddress;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class OrderTest {

    private Order createOrder() {
        OrderItem item = new OrderItem(
                "product-1",
                "Test product",
                Money.of("100.00"),
                1
        );

        ShippingAddress address = new ShippingAddress(
                "Test recipient",
                "09123456789",
                "Tehran",
                "Tehran",
                "Test street",
                "1234567890"
        );

        return new Order("order-1", "user-1", List.of(item), address);
    }

    @Test
    void pendingOrderCanBeCancelled() {
        Order order = createOrder();

        order.updateStatus(OrderStatus.CANCELLED);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void pendingOrderCannotBeConfirmedThroughStatusUpdate() {
        Order order = createOrder();

        assertThrows(
                DomainException.class,
                () -> order.updateStatus(OrderStatus.CONFIRMED)
        );

        assertEquals(OrderStatus.PENDING, order.getStatus());
    }

    @Test
    void successfulPaymentConfirmsPendingOrder() {
        Order order = createOrder();

        order.markPaid();

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
        assertDoesNotThrow(() -> order.updateStatus(OrderStatus.PROCESSING));
        assertEquals(OrderStatus.PROCESSING, order.getStatus());
    }

    @Test
    void confirmedOrderCanBeCancelled() {
        Order order = createOrder();
        order.markPaid();

        order.updateStatus(OrderStatus.CANCELLED);

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void orderCanMoveThroughFulfillmentStatusesInOrder() {
        Order order = createOrder();
        order.markPaid();

        order.updateStatus(OrderStatus.PROCESSING);
        assertEquals(OrderStatus.PROCESSING, order.getStatus());

        order.updateStatus(OrderStatus.SHIPPED);
        assertEquals(OrderStatus.SHIPPED, order.getStatus());

        order.updateStatus(OrderStatus.DELIVERED);
        assertEquals(OrderStatus.DELIVERED, order.getStatus());
    }

    @Test
    void orderCannotSkipFulfillmentStatuses() {
        Order order = createOrder();
        order.markPaid();

        assertThrows(
                DomainException.class,
                () -> order.updateStatus(OrderStatus.SHIPPED)
        );

        assertEquals(OrderStatus.CONFIRMED, order.getStatus());
    }

    @Test
    void deliveredOrderCannotChangeStatus() {
        Order order = createOrder();
        order.markPaid();
        order.updateStatus(OrderStatus.PROCESSING);
        order.updateStatus(OrderStatus.SHIPPED);
        order.updateStatus(OrderStatus.DELIVERED);

        assertThrows(
                DomainException.class,
                () -> order.updateStatus(OrderStatus.CANCELLED)
        );

        assertEquals(OrderStatus.DELIVERED, order.getStatus());
    }

    @Test
    void cancelledOrderCannotBePaidOrReopened() {
        Order order = createOrder();
        order.updateStatus(OrderStatus.CANCELLED);

        assertThrows(DomainException.class, order::markPaid);

        assertThrows(
                DomainException.class,
                () -> order.updateStatus(OrderStatus.PROCESSING)
        );

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
    }

    @Test
    void updatingToCurrentStatusIsIdempotent() {
        Order order = createOrder();

        assertDoesNotThrow(() -> order.updateStatus(OrderStatus.PENDING));
        assertEquals(OrderStatus.PENDING, order.getStatus());
    }
}
