-- =========================================================
-- ONLINE SHOP DATABASE - FULL SCHEMA
-- PostgreSQL
--
-- Creates all 12 tables from scratch.
-- Use this file only for a NEW, empty database.
--
-- For an existing database, use schema.sql instead.
-- =========================================================


-- =========================================================
-- 0. USERS
-- =========================================================

CREATE TABLE users (
    id VARCHAR(36) PRIMARY KEY,

    full_name VARCHAR(255) NOT NULL
        CHECK (LENGTH(TRIM(full_name)) > 0),

    email VARCHAR(255),

    phone_number VARCHAR(20),

    password_hash VARCHAR(255) NOT NULL
        CHECK (LENGTH(TRIM(password_hash)) > 0),

    role VARCHAR(20) NOT NULL
        CHECK (role IN ('CUSTOMER', 'ADMIN')),

    created_at TIMESTAMP NOT NULL,

    active BOOLEAN NOT NULL DEFAULT TRUE,

    CONSTRAINT chk_users_email_or_phone
        CHECK (
            (
                email IS NOT NULL
                AND BTRIM(email) <> ''
            )
            OR
            (
                phone_number IS NOT NULL
                AND BTRIM(phone_number) <> ''
            )
        ),

    CONSTRAINT chk_users_email_format
        CHECK (
            email IS NULL
            OR email ~ '^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,}$'
        ),

    CONSTRAINT chk_users_email_lowercase
        CHECK (email IS NULL OR email = LOWER(email)),

    CONSTRAINT chk_users_phone_format
        CHECK (
            phone_number IS NULL
            OR phone_number ~ '^09[0-9]{9}$'
        )
);


-- A non-null email or phone number must be unique.
CREATE UNIQUE INDEX uq_users_email
    ON users(email)
    WHERE email IS NOT NULL;

CREATE UNIQUE INDEX uq_users_phone_number
    ON users(phone_number)
    WHERE phone_number IS NOT NULL;


-- =========================================================
-- 1. USER ADDRESSES
-- =========================================================

CREATE TABLE user_addresses (
    id VARCHAR(36) PRIMARY KEY,

    user_id VARCHAR(36) NOT NULL,

    title VARCHAR(255) NOT NULL
        CHECK (LENGTH(TRIM(title)) > 0),

    recipient_name VARCHAR(255) NOT NULL
        CHECK (LENGTH(TRIM(recipient_name)) > 0),

    province VARCHAR(100) NOT NULL
        CHECK (LENGTH(TRIM(province)) > 0),

    city VARCHAR(100) NOT NULL
        CHECK (LENGTH(TRIM(city)) > 0),

    street TEXT NOT NULL
        CHECK (LENGTH(TRIM(street)) > 0),

    postal_code VARCHAR(10) NOT NULL
        CHECK (postal_code ~ '^[0-9]{10}$'),

    phone_number VARCHAR(20) NOT NULL
        CHECK (phone_number ~ '^09[0-9]{9}$'),

    is_default BOOLEAN NOT NULL DEFAULT FALSE,

    CONSTRAINT fk_user_addresses_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);


CREATE INDEX idx_user_addresses_user
    ON user_addresses(user_id);

-- Each user can have at most one default address.
CREATE UNIQUE INDEX uq_user_addresses_default
    ON user_addresses(user_id)
    WHERE is_default = TRUE;


-- 1. CATEGORIES
-- =========================================================

CREATE TABLE categories (
    id VARCHAR(36) PRIMARY KEY,

    name VARCHAR(255) NOT NULL,

    description TEXT NOT NULL,

    active BOOLEAN NOT NULL DEFAULT TRUE
);


-- =========================================================
-- 2. PRODUCTS
-- =========================================================

CREATE TABLE products (
    id VARCHAR(36) PRIMARY KEY,

    category_id VARCHAR(36) NOT NULL,

    name VARCHAR(255) NOT NULL,

    description TEXT NOT NULL,

    brand VARCHAR(255) NOT NULL,

    price NUMERIC(19, 2) NOT NULL
        CHECK (price >= 0),

    stock_quantity INTEGER NOT NULL
        CHECK (stock_quantity >= 0),

    active BOOLEAN NOT NULL DEFAULT TRUE,

    created_at TIMESTAMP NOT NULL,

    average_rating NUMERIC(3, 2) NOT NULL DEFAULT 0
        CHECK (average_rating BETWEEN 0 AND 5),

    review_count INTEGER NOT NULL DEFAULT 0
        CHECK (review_count >= 0),

    view_count BIGINT NOT NULL DEFAULT 0
        CHECK (view_count >= 0),

    CONSTRAINT fk_products_category
        FOREIGN KEY (category_id)
        REFERENCES categories(id)
        ON DELETE RESTRICT
);


-- =========================================================
-- 3. CARTS
-- One cart per user.
-- =========================================================

CREATE TABLE carts (
    id VARCHAR(36) PRIMARY KEY,

    user_id VARCHAR(36) NOT NULL UNIQUE,

    CONSTRAINT fk_carts_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE CASCADE
);


-- =========================================================
-- 4. CART ITEMS
-- A product can appear only once in a cart.
-- =========================================================

CREATE TABLE cart_items (
    cart_id VARCHAR(36) NOT NULL,

    product_id VARCHAR(36) NOT NULL,

    quantity INTEGER NOT NULL
        CHECK (quantity > 0),

    PRIMARY KEY (cart_id, product_id),

    CONSTRAINT fk_cart_items_cart
        FOREIGN KEY (cart_id)
        REFERENCES carts(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_cart_items_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT
);


-- =========================================================
-- 5. ORDERS
-- Shipping address is stored as a snapshot.
-- =========================================================

CREATE TABLE orders (
    id VARCHAR(36) PRIMARY KEY,

    user_id VARCHAR(36) NOT NULL,

    total_amount NUMERIC(19, 2) NOT NULL
        CHECK (total_amount >= 0),

    status VARCHAR(30) NOT NULL
        CHECK (status IN (
            'PENDING',
            'CONFIRMED',
            'PROCESSING',
            'SHIPPED',
            'DELIVERED',
            'CANCELLED'
        )),

    created_at TIMESTAMP NOT NULL,

    recipient_name VARCHAR(255) NOT NULL,

    phone_number VARCHAR(30) NOT NULL,

    province VARCHAR(100) NOT NULL,

    city VARCHAR(100) NOT NULL,

    street TEXT NOT NULL,

    postal_code VARCHAR(10) NOT NULL
        CHECK (postal_code ~ '^[0-9]{10}$'),

    CONSTRAINT fk_orders_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT
);


-- =========================================================
-- 6. ORDER ITEMS
-- Product name and price are historical snapshots.
-- =========================================================

CREATE TABLE order_items (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    order_id VARCHAR(36) NOT NULL,

    product_id VARCHAR(36) NOT NULL,

    product_name VARCHAR(255) NOT NULL,

    unit_price NUMERIC(19, 2) NOT NULL
        CHECK (unit_price >= 0),

    quantity INTEGER NOT NULL
        CHECK (quantity > 0),

    CONSTRAINT fk_order_items_order
        FOREIGN KEY (order_id)
        REFERENCES orders(id)
        ON DELETE CASCADE,

    CONSTRAINT fk_order_items_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT
);


-- =========================================================
-- 7. PAYMENTS
-- At most one payment per order.
-- =========================================================

CREATE TABLE payments (
    id VARCHAR(36) PRIMARY KEY,

    order_id VARCHAR(36) NOT NULL UNIQUE,

    amount NUMERIC(19, 2) NOT NULL
        CHECK (amount >= 0),

    status VARCHAR(30) NOT NULL
        CHECK (status IN (
            'PENDING',
            'SUCCESSFUL',
            'FAILED',
            'REFUNDED'
        )),

    CONSTRAINT fk_payments_order
        FOREIGN KEY (order_id)
        REFERENCES orders(id)
        ON DELETE RESTRICT
);


-- =========================================================
-- 8. PAYMENT TRANSACTIONS
-- Transaction ID is unique within each payment.
-- =========================================================

CREATE TABLE payment_transactions (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    payment_id VARCHAR(36) NOT NULL,

    transaction_id VARCHAR(255) NOT NULL,

    amount NUMERIC(19, 2) NOT NULL
        CHECK (amount >= 0),

    created_at TIMESTAMP NOT NULL,

    CONSTRAINT uq_payment_transaction
        UNIQUE (payment_id, transaction_id),

    CONSTRAINT fk_payment_transactions_payment
        FOREIGN KEY (payment_id)
        REFERENCES payments(id)
        ON DELETE CASCADE
);


-- =========================================================
-- 9. REVIEWS
-- Multiple reviews per user/product are allowed.
-- =========================================================

CREATE TABLE reviews (
    id VARCHAR(36) PRIMARY KEY,

    user_id VARCHAR(36) NOT NULL,

    product_id VARCHAR(36) NOT NULL,

    rating SMALLINT NOT NULL
        CHECK (rating BETWEEN 1 AND 5),

    comment VARCHAR(500) NOT NULL
        CHECK (LENGTH(TRIM(comment)) > 0),

    created_at TIMESTAMP NOT NULL,

    CONSTRAINT fk_reviews_user
        FOREIGN KEY (user_id)
        REFERENCES users(id)
        ON DELETE RESTRICT,

    CONSTRAINT fk_reviews_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT
);


-- =========================================================
-- 10. STOCK CHANGES
-- Positive quantity_change = stock increase.
-- Negative quantity_change = stock decrease.
-- =========================================================

CREATE TABLE stock_changes (
    id BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,

    product_id VARCHAR(36) NOT NULL,

    quantity_change INTEGER NOT NULL
        CHECK (quantity_change <> 0),

    reason TEXT NOT NULL,

    created_at TIMESTAMP NOT NULL,

    CONSTRAINT fk_stock_changes_product
        FOREIGN KEY (product_id)
        REFERENCES products(id)
        ON DELETE RESTRICT
);


-- =========================================================
-- 11. INDEXES
-- =========================================================

-- Product queries

CREATE INDEX idx_products_category
    ON products(category_id);

CREATE INDEX idx_products_active
    ON products(active);

CREATE INDEX idx_products_price
    ON products(price);

CREATE INDEX idx_products_created_at
    ON products(created_at DESC);

CREATE INDEX idx_products_rating
    ON products(average_rating DESC);


-- Cart queries

CREATE INDEX idx_cart_items_product
    ON cart_items(product_id);


-- Order queries

CREATE INDEX idx_orders_user
    ON orders(user_id);

CREATE INDEX idx_orders_status
    ON orders(status);

CREATE INDEX idx_orders_created_at
    ON orders(created_at DESC);


-- Order item queries

CREATE INDEX idx_order_items_product
    ON order_items(product_id);


-- Payment queries

CREATE INDEX idx_payment_transactions_payment
    ON payment_transactions(payment_id);


-- Review queries

CREATE INDEX idx_reviews_product
    ON reviews(product_id);

CREATE INDEX idx_reviews_user
    ON reviews(user_id);

CREATE INDEX idx_reviews_created_at
    ON reviews(created_at DESC);


-- Stock history queries

CREATE INDEX idx_stock_changes_product
    ON stock_changes(product_id);

CREATE INDEX idx_stock_changes_created_at
    ON stock_changes(created_at DESC);


-- =========================================================
-- END OF SCHEMA
-- =========================================================

