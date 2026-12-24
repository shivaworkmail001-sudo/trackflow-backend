-- One row per try to pay an order. An order can have several tries, but only one of them ends as PAID.
CREATE TABLE payments (
    id                  BIGINT         NOT NULL AUTO_INCREMENT PRIMARY KEY,
    order_id            BIGINT         NOT NULL,
    provider            VARCHAR(20)    NOT NULL,
    provider_order_id   VARCHAR(64)    NOT NULL,
    provider_payment_id VARCHAR(64)    NULL,
    amount              DECIMAL(14, 2) NOT NULL,
    currency            VARCHAR(3)     NOT NULL,
    status              VARCHAR(20)    NOT NULL,
    created_by          BIGINT         NOT NULL,
    created_at          DATETIME(6)    NOT NULL,
    updated_at          DATETIME(6)    NOT NULL,
    CONSTRAINT uk_payments_provider_order UNIQUE (provider_order_id),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders (id),
    CONSTRAINT fk_payments_user FOREIGN KEY (created_by) REFERENCES users (id)
);

CREATE INDEX ix_payments_order ON payments (order_id);

ALTER TABLE orders
    ADD COLUMN paid    BIT(1)      NOT NULL DEFAULT 0,
    ADD COLUMN paid_at DATETIME(6) NULL;
