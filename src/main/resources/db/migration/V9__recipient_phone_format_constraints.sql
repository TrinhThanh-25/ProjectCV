-- Keep historical rows unchanged; audit them before validating these constraints.
-- New inserts and updates must use the same phone format as address validation.
ALTER TABLE addresses
    ADD CONSTRAINT ck_addresses_recipient_phone_format
    CHECK (char_length(recipient_phone) = 10 AND recipient_phone ~ '^0[0-9]{9}$') NOT VALID;

ALTER TABLE orders
    ADD CONSTRAINT ck_orders_recipient_phone_snapshot_format
    CHECK (char_length(recipient_phone_snapshot) = 10
        AND recipient_phone_snapshot ~ '^0[0-9]{9}$') NOT VALID;
