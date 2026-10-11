ALTER TABLE epay_voucher.vouchers ADD COLUMN idempotency_key VARCHAR(100);
CREATE UNIQUE INDEX ux_voucher_creator_idempotency
    ON epay_voucher.vouchers(creator_customer_id, idempotency_key)
    WHERE idempotency_key IS NOT NULL;