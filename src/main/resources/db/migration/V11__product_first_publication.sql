-- Historical rows must not appear newly published after upgrade.
ALTER TABLE products ADD COLUMN first_published_at TIMESTAMPTZ;
ALTER TABLE products ADD COLUMN publication_history_unknown BOOLEAN NOT NULL DEFAULT TRUE;
ALTER TABLE products ALTER COLUMN publication_history_unknown SET DEFAULT FALSE;

-- Also cover SQL imports and bulk updates that bypass entity lifecycle callbacks.
CREATE FUNCTION record_product_first_publication() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
 IF TG_OP='UPDATE' AND OLD.first_published_at IS NOT NULL THEN
  NEW.first_published_at:=OLD.first_published_at;
 ELSIF NOT NEW.publication_history_unknown AND NEW.first_published_at IS NULL AND NEW.product_status='ACTIVE' THEN
  NEW.first_published_at:=CURRENT_TIMESTAMP;
 END IF;
 RETURN NEW;
END $$;
CREATE TRIGGER product_first_publication BEFORE INSERT OR UPDATE ON products
FOR EACH ROW EXECUTE FUNCTION record_product_first_publication();
