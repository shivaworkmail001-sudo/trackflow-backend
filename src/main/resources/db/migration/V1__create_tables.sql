CREATE TABLE users (
    id            BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    username      VARCHAR(50)  NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    full_name     VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    created_at    DATETIME(6)  NOT NULL,
    CONSTRAINT uk_users_username UNIQUE (username),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'DRIVER'))
);

CREATE TABLE orders (
    id               BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_number     VARCHAR(20)  NOT NULL,
    customer_name    VARCHAR(100) NOT NULL,
    customer_phone   VARCHAR(20)  NOT NULL,
    pickup_address   VARCHAR(255) NOT NULL,
    delivery_address VARCHAR(255) NOT NULL,
    item_description VARCHAR(255) NOT NULL,
    status           VARCHAR(20)  NOT NULL,
    driver_id        BIGINT       NULL,
    created_by       BIGINT       NOT NULL,
    created_at       DATETIME(6)  NOT NULL,
    updated_at       DATETIME(6)  NOT NULL,
    version          BIGINT       NOT NULL,
    CONSTRAINT uk_orders_number UNIQUE (order_number),
    CONSTRAINT fk_orders_driver FOREIGN KEY (driver_id) REFERENCES users (id),
    CONSTRAINT fk_orders_created_by FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_orders_status CHECK (status IN ('CREATED', 'ASSIGNED', 'PICKED_UP', 'DELIVERED'))
);

CREATE INDEX ix_orders_status_created ON orders (status, created_at);
CREATE INDEX ix_orders_driver_created ON orders (driver_id, created_at);

CREATE TABLE order_status_history (
    id          BIGINT      NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id    BIGINT      NOT NULL,
    from_status VARCHAR(20) NULL,
    to_status   VARCHAR(20) NOT NULL,
    changed_by  BIGINT      NOT NULL,
    changed_at  DATETIME(6) NOT NULL,
    CONSTRAINT fk_history_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_history_user FOREIGN KEY (changed_by) REFERENCES users (id)
);
