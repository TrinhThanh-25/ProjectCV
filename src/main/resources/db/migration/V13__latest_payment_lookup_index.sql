-- Measured with 10,001 attempts: avoids scanning unrelated payments for each order/tab predicate.
CREATE INDEX idx_payments_order_latest ON payments(order_id, id DESC);
