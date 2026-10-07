ALTER TABLE payments
    ALTER COLUMN order_id SET NOT NULL;

CREATE INDEX idx_payments_order_latest
    ON payments (order_id, id DESC);
