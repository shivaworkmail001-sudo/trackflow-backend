CREATE TABLE products (
    id          BIGINT       NOT NULL AUTO_INCREMENT PRIMARY KEY,
    sku         VARCHAR(40)  NOT NULL,
    name        VARCHAR(150) NOT NULL,
    description VARCHAR(500) NULL,
    unit        VARCHAR(20)  NOT NULL,
    active      BIT(1)       NOT NULL,
    created_at  DATETIME(6)  NOT NULL,
    updated_at  DATETIME(6)  NOT NULL,
    version     BIGINT       NOT NULL,
    CONSTRAINT uk_products_sku UNIQUE (sku)
);

CREATE INDEX ix_products_name ON products (name);

-- One price row for one product. valid_from and valid_to are calendar dates and both days are included.
-- The service makes sure two rows of one product never overlap.
CREATE TABLE rate_sheets (
    id         BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    product_id BIGINT         NOT NULL,
    rate       DECIMAL(12, 2) NOT NULL,
    valid_from DATE           NOT NULL,
    valid_to   DATE           NOT NULL,
    created_by BIGINT         NOT NULL,
    created_at DATETIME(6)    NOT NULL,
    updated_at DATETIME(6)    NOT NULL,
    CONSTRAINT fk_rates_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_rates_user FOREIGN KEY (created_by) REFERENCES users (id),
    CONSTRAINT ck_rates_dates CHECK (valid_to >= valid_from),
    CONSTRAINT ck_rates_rate CHECK (rate >= 0)
);

CREATE INDEX ix_rates_product_dates ON rate_sheets (product_id, valid_from, valid_to);

-- Orders keep a copy of the price they were sold at. Old orders have no product.
ALTER TABLE orders
    ADD COLUMN product_id    BIGINT         NULL,
    ADD COLUMN rate_sheet_id BIGINT         NULL,
    ADD COLUMN quantity      INT            NULL,
    ADD COLUMN unit_rate     DECIMAL(12, 2) NULL,
    ADD COLUMN total_amount  DECIMAL(14, 2) NULL,
    ADD CONSTRAINT fk_orders_product FOREIGN KEY (product_id) REFERENCES products (id),
    ADD CONSTRAINT fk_orders_rate_sheet FOREIGN KEY (rate_sheet_id) REFERENCES rate_sheets (id);

CREATE INDEX ix_orders_product ON orders (product_id);
