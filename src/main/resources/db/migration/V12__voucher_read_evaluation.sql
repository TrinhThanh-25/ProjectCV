-- Read-only numeric calculation equivalent to VoucherDiscountCalculator (HALF_UP for nonnegative values).
CREATE FUNCTION voucher_read_discount(base NUMERIC, kind TEXT, value NUMERIC, minimum NUMERIC, cap NUMERIC)
RETURNS NUMERIC LANGUAGE SQL IMMUTABLE AS $$
 SELECT CASE WHEN base<=0 OR (minimum IS NOT NULL AND base<minimum) OR kind IS NULL OR value IS NULL OR value<0 OR cap<0 THEN 0
 ELSE greatest(0,least(base,coalesce(cap,base),CASE WHEN kind='PERCENTAGE' THEN round(base*value/100,2) ELSE value END)) END
$$;

-- p_slot: PLATFORM replaces platform voucher, SHOP replaces only p_shop's selection.
-- Null candidate is the empty-slot baseline. No cart writes, locks, redemption or reservation.
CREATE FUNCTION voucher_read_total(p_user BIGINT, p_slot TEXT, p_shop BIGINT, p_candidate BIGINT, p_now TIMESTAMPTZ)
RETURNS TABLE(payable NUMERIC, eligible BOOLEAN, problem TEXT) LANGUAGE plpgsql STABLE AS $$
DECLARE cart_key BIGINT; platform_key BIGINT; shop_key BIGINT; shop_row RECORD;
 v RECORD; base NUMERIC; subtotal NUMERIC; discount NUMERIC; total NUMERIC:=0; remaining NUMERIC:=0;
 selected_count BIGINT; allocation INTEGER; usage BIGINT;
BEGIN
 SELECT id,platform_voucher_id INTO cart_key,platform_key FROM carts WHERE user_id=p_user;
 SELECT count(*) INTO selected_count FROM cart_items WHERE cart_id=cart_key AND is_selected;
 IF selected_count=0 THEN RETURN QUERY SELECT 0::NUMERIC,false,'EMPTY_CART'::TEXT; RETURN; END IF;
 -- Checkout rejects unavailable selected items instead of silently dropping them.
 IF EXISTS(SELECT 1 FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id JOIN products pr ON pr.id=pv.product_id JOIN shops sh ON sh.id=pr.shop_id WHERE ci.cart_id=cart_key AND ci.is_selected AND (pr.product_status<>'ACTIVE' OR sh.shop_status<>'ACTIVE')) THEN
 RETURN QUERY SELECT 0::NUMERIC,false,'INACTIVE_ITEM'::TEXT; RETURN; END IF;
 IF EXISTS(SELECT 1 FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id WHERE ci.cart_id=cart_key AND ci.is_selected AND (pv.selling_price IS NULL OR pv.selling_price<0)) THEN
 RETURN QUERY SELECT 0::NUMERIC,false,'INVALID_PRICE'::TEXT; RETURN; END IF;
 IF EXISTS(SELECT 1 FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id LEFT JOIN inventories i ON i.product_variant_id=pv.id WHERE ci.cart_id=cart_key AND ci.is_selected AND coalesce(i.on_hand_quantity-i.reserved_quantity,0)<ci.quantity) THEN
 RETURN QUERY SELECT 0::NUMERIC,false,'STOCK'::TEXT; RETURN; END IF;
 IF p_slot='PLATFORM' THEN platform_key:=p_candidate; END IF;
 IF p_slot='SHOP' AND NOT EXISTS(SELECT 1 FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id JOIN products pr ON pr.id=pv.product_id WHERE ci.cart_id=cart_key AND ci.is_selected AND pr.shop_id=p_shop) THEN
 RETURN QUERY SELECT 0::NUMERIC,false,'NOT_APPLICABLE'::TEXT; RETURN; END IF;
 FOR shop_row IN SELECT pr.shop_id,sum(pv.selling_price*ci.quantity) AS subtotal FROM cart_items ci JOIN product_variants pv ON pv.id=ci.product_variant_id JOIN products pr ON pr.id=pv.product_id WHERE ci.cart_id=cart_key AND ci.is_selected GROUP BY pr.shop_id LOOP
  subtotal:=shop_row.subtotal; discount:=0; shop_key:=NULL;
  SELECT csv.shop_voucher_id INTO shop_key FROM cart_shop_vouchers csv JOIN shop_vouchers sv ON sv.id=csv.shop_voucher_id WHERE csv.cart_id=cart_key AND sv.shop_id=shop_row.shop_id ORDER BY csv.id LIMIT 1;
  IF p_slot='SHOP' AND shop_row.shop_id=p_shop THEN shop_key:=p_candidate; END IF;
  IF shop_key IS NOT NULL THEN
   SELECT * INTO v FROM shop_vouchers WHERE id=shop_key;
   IF v.valid_from>p_now OR v.valid_until<=p_now THEN RETURN QUERY SELECT 0::NUMERIC,false,'INACTIVE'::TEXT; RETURN; END IF;
   SELECT count(*) INTO usage FROM shop_voucher_redemptions WHERE shop_voucher_id=shop_key;
   IF v.usage_limit IS NOT NULL AND usage>=v.usage_limit THEN RETURN QUERY SELECT 0::NUMERIC,false,'QUOTA'::TEXT; RETURN; END IF;
   discount:=voucher_read_discount(subtotal,v.discount_type,v.discount_value,v.minimum_spend,v.maximum_discount);
   IF discount<=0 THEN RETURN QUERY SELECT 0::NUMERIC,false,'NOT_APPLICABLE'::TEXT; RETURN; END IF;
  END IF;
  remaining:=remaining+subtotal-discount;
  -- Shipping is the existing fixed checkout fee per selected shop; it cancels in savings.
  total:=total+subtotal-discount+10000;
 END LOOP;
 IF platform_key IS NOT NULL THEN
  SELECT * INTO v FROM platform_vouchers WHERE id=platform_key;
  IF v.valid_from>p_now OR v.valid_until<=p_now THEN RETURN QUERY SELECT 0::NUMERIC,false,'INACTIVE'::TEXT; RETURN; END IF;
  SELECT count(*) INTO usage FROM platform_voucher_redemptions WHERE platform_voucher_id=platform_key;
  IF v.usage_limit IS NOT NULL AND usage>=v.usage_limit THEN RETURN QUERY SELECT 0::NUMERIC,false,'QUOTA'::TEXT; RETURN; END IF;
  SELECT quantity INTO allocation FROM user_platform_vouchers WHERE user_id=p_user AND platform_voucher_id=platform_key;
  IF coalesce(allocation,0)<=0 THEN RETURN QUERY SELECT 0::NUMERIC,false,'ALLOCATION'::TEXT; RETURN; END IF;
  discount:=voucher_read_discount(remaining,v.discount_type,v.discount_value,v.minimum_spend,v.maximum_discount);
  IF discount<=0 THEN RETURN QUERY SELECT 0::NUMERIC,false,'NOT_APPLICABLE'::TEXT; RETURN; END IF;
  total:=total-discount;
 END IF;
 RETURN QUERY SELECT total,true,NULL::TEXT;
END $$;
