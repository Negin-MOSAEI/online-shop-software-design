package org.example.infrastructure.persistence.jdbc;

import org.example.model.exception.NotFoundException;

import org.example.infrastructure.persistence.ConnectionProvider;
import org.example.model.entity.Order;
import org.example.model.enums.OrderStatus;
import org.example.model.exception.ValidationException;
import org.example.model.vo.Money;
import org.example.model.vo.OrderItem;
import org.example.model.vo.ShippingAddress;
import org.example.repository.OrderRepository;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public class JdbcOrderRepository implements OrderRepository {
    private final ConnectionProvider connectionProvider;

    public JdbcOrderRepository(ConnectionProvider connectionProvider) {
        if (connectionProvider == null) {
            throw new IllegalArgumentException(
                    "Connection provider cannot be null.");
        }
        this.connectionProvider = connectionProvider;
    }

    private static final String ORDER_COLUMNS = """
            id, user_id, total_amount, status, created_at,
            recipient_name, phone_number, province,
            city, street, postal_code
            """;

    @Override
    public void save(Order order) {
        if (order == null) {
            throw new ValidationException("Order cannot be null.");
        }

        String orderSql = """
                INSERT INTO orders (
                    id, user_id, total_amount, status, created_at,
                    recipient_name, phone_number, province,
                    city, street, postal_code
                )
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;

        String itemSql = """
                INSERT INTO order_items (
                    order_id, product_id, product_name,
                    unit_price, quantity
                )
                VALUES (?, ?, ?, ?, ?)
                """;

        try (Connection connection = connectionProvider.getConnection()) {
            connection.setAutoCommit(false);

            try {
                try (PreparedStatement orderStatement =
                             connection.prepareStatement(orderSql)) {

                    ShippingAddress address = order.getShippingAddress();

                    orderStatement.setString(1, order.getId());
                    orderStatement.setString(2, order.getUserId());
                    orderStatement.setBigDecimal(
                            3, order.getTotalAmount().getAmount());
                    orderStatement.setString(4, order.getStatus().name());
                    orderStatement.setTimestamp(
                            5, Timestamp.valueOf(order.getCreatedAt()));
                    orderStatement.setString(6, address.getRecipientName());
                    orderStatement.setString(7, address.getPhoneNumber());
                    orderStatement.setString(8, address.getProvince());
                    orderStatement.setString(9, address.getCity());
                    orderStatement.setString(10, address.getStreet());
                    orderStatement.setString(11, address.getPostalCode());

                    orderStatement.executeUpdate();
                }

                try (PreparedStatement itemStatement =
                             connection.prepareStatement(itemSql)) {

                    for (OrderItem item : order.getItems()) {
                        itemStatement.setString(1, order.getId());
                        itemStatement.setString(2, item.getProductId());
                        itemStatement.setString(3, item.getProductName());
                        itemStatement.setBigDecimal(
                                4, item.getUnitPrice().getAmount());
                        itemStatement.setInt(5, item.getQuantity());

                        itemStatement.addBatch();
                    }

                    itemStatement.executeBatch();
                }

                connection.commit();

            } catch (SQLException | RuntimeException e) {
                try {
                    connection.rollback();
                } catch (SQLException rollbackException) {
                    e.addSuppressed(rollbackException);
                }

                if (e instanceof SQLException) {
                    throw new PersistenceException(
                            "Could not save order.", e);
                }

                throw (RuntimeException) e;
            }

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not complete order transaction.", e);
        }
    }

    @Override
    public Optional<Order> findById(String id) {
        if (id == null || id.isBlank()) {
            throw new ValidationException("Order ID cannot be empty.");
        }

        try (Connection connection = connectionProvider.getConnection()) {
            return findOrderById(connection, id.trim());

        } catch (SQLException e) {
            throw new PersistenceException("Could not find order.", e);
        }
    }

    @Override
    public List<Order> findByUserId(String userId) {
        if (userId == null || userId.isBlank()) {
            throw new ValidationException("User ID cannot be empty.");
        }

        String sql = """
                SELECT %s
                FROM orders
                WHERE user_id = ?
                ORDER BY created_at DESC
                """.formatted(ORDER_COLUMNS);

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, userId.trim());

            return findOrders(connection, statement);

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not retrieve user orders.", e);
        }
    }

    @Override
    public List<Order> findAll() {
        String sql = """
                SELECT %s
                FROM orders
                ORDER BY created_at DESC
                """.formatted(ORDER_COLUMNS);

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            return findOrders(connection, statement);

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not retrieve orders.", e);
        }
    }

    @Override
    public void update(Order order) {
        if (order == null) {
            throw new ValidationException("Order cannot be null.");
        }

        String sql = """
                UPDATE orders
                SET status = ?
                WHERE id = ?
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, order.getStatus().name());
            statement.setString(2, order.getId());

            if (statement.executeUpdate() == 0) {
                throw new NotFoundException(
                        "Order not found: " + order.getId());
            }

        } catch (SQLException e) {
            throw new PersistenceException("Could not update order.", e);
        }
    }

    @Override
    public boolean hasUserPurchasedProduct(String userId, String productId) {
        if (userId == null || userId.isBlank()
                || productId == null || productId.isBlank()) {
            return false;
        }

        String sql = """
                SELECT EXISTS (
                    SELECT 1
                    FROM orders o
                    JOIN order_items oi ON oi.order_id = o.id
                    WHERE o.user_id = ?
                      AND oi.product_id = ?
                      AND o.status IN (
                          'CONFIRMED',
                          'PROCESSING',
                          'SHIPPED',
                          'DELIVERED'
                      )
                )
                """;

        try (Connection connection = connectionProvider.getConnection();
             PreparedStatement statement = connection.prepareStatement(sql)) {

            statement.setString(1, userId.trim());
            statement.setString(2, productId.trim());

            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getBoolean(1);
            }

        } catch (SQLException e) {
            throw new PersistenceException(
                    "Could not verify whether the user purchased the product.", e);
        }
    }

    private List<Order> findOrders(
            Connection connection,
            PreparedStatement statement) throws SQLException {

        List<OrderData> orderDataList = new ArrayList<>();
        List<String> orderIds = new ArrayList<>();

        try (ResultSet result = statement.executeQuery()) {
            while (result.next()) {
                String orderId = result.getString("id");
                orderIds.add(orderId);

                orderDataList.add(new OrderData(
                        orderId,
                        result.getString("user_id"),
                        new Money(result.getBigDecimal("total_amount")),
                        OrderStatus.valueOf(result.getString("status")),
                        result.getTimestamp("created_at").toLocalDateTime(),
                        new ShippingAddress(
                                result.getString("recipient_name"),
                                result.getString("phone_number"),
                                result.getString("province"),
                                result.getString("city"),
                                result.getString("street"),
                                result.getString("postal_code")
                        )
                ));
            }
        }

        if (orderIds.isEmpty()) {
            return List.of();
        }

        Map<String, List<OrderItem>> itemsByOrderId =
                findOrderItemsForOrders(connection, orderIds);

        List<Order> orders = new ArrayList<>();

        for (OrderData data : orderDataList) {
            List<OrderItem> items = itemsByOrderId.getOrDefault(
                    data.id(),
                    List.of()
            );

            Order order = new Order(
                    data.id(),
                    data.userId(),
                    items,
                    data.shippingAddress(),
                    data.createdAt(),
                    data.status()
            );

            if (order.getTotalAmount().compareTo(data.totalAmount()) != 0) {
                throw new IllegalStateException(
                        "Stored order total does not match its items: "
                                + data.id());
            }

            orders.add(order);
        }

        return orders;
    }

    private Optional<Order> findOrderById(
            Connection connection, String orderId) throws SQLException {

        String sql = "SELECT " + ORDER_COLUMNS
                + " FROM orders WHERE id = ?";

        String userId;
        Money totalAmount;
        OrderStatus status;
        java.time.LocalDateTime createdAt;
        ShippingAddress shippingAddress;

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, orderId);

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }

                userId = result.getString("user_id");
                totalAmount = new Money(result.getBigDecimal("total_amount"));
                status = OrderStatus.valueOf(result.getString("status"));
                createdAt = result.getTimestamp("created_at").toLocalDateTime();

                shippingAddress = new ShippingAddress(
                        result.getString("recipient_name"),
                        result.getString("phone_number"),
                        result.getString("province"),
                        result.getString("city"),
                        result.getString("street"),
                        result.getString("postal_code")
                );
            }
        }

        List<OrderItem> items = findOrderItems(connection, orderId);

        Order order = new Order(
                orderId,
                userId,
                items,
                shippingAddress,
                createdAt,
                status
        );

        if (order.getTotalAmount().compareTo(totalAmount) != 0) {
            throw new IllegalStateException(
                    "Stored order total does not match its items: " + orderId);
        }

        return Optional.of(order);
    }

    private Map<String, List<OrderItem>> findOrderItemsForOrders(
            Connection connection,
            List<String> orderIds) throws SQLException {

        String placeholders = String.join(
                ", ",
                java.util.Collections.nCopies(orderIds.size(), "?")
        );

        String sql = """
                SELECT order_id, product_id, product_name, unit_price, quantity
                FROM order_items
                WHERE order_id IN (%s)
                ORDER BY order_id, id
                """.formatted(placeholders);

        Map<String, List<OrderItem>> itemsByOrderId = new LinkedHashMap<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            for (int i = 0; i < orderIds.size(); i++) {
                statement.setString(i + 1, orderIds.get(i));
            }

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    String orderId = result.getString("order_id");

                    OrderItem item = new OrderItem(
                            result.getString("product_id"),
                            result.getString("product_name"),
                            new Money(result.getBigDecimal("unit_price")),
                            result.getInt("quantity")
                    );

                    itemsByOrderId
                            .computeIfAbsent(
                                    orderId,
                                    ignored -> new ArrayList<>())
                            .add(item);
                }
            }
        }

        return itemsByOrderId;
    }
    private List<OrderItem> findOrderItems(
            Connection connection, String orderId) throws SQLException {

        String sql = """
                SELECT product_id, product_name, unit_price, quantity
                FROM order_items
                WHERE order_id = ?
                ORDER BY id
                """;

        List<OrderItem> items = new ArrayList<>();

        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, orderId);

            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    items.add(new OrderItem(
                            result.getString("product_id"),
                            result.getString("product_name"),
                            new Money(result.getBigDecimal("unit_price")),
                            result.getInt("quantity")
                    ));
                }
            }
        }

        return items;
    }

    private record OrderData(
            String id,
            String userId,
            Money totalAmount,
            OrderStatus status,
            java.time.LocalDateTime createdAt,
            ShippingAddress shippingAddress
    ) {
    }}
