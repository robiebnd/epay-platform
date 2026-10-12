-- Align the voucher attempt counter with the Java int mapping.
-- V31 originally used SMALLINT, while QrVoucher.failedPasswordAttempts is an int.
ALTER TABLE epay_voucher.vouchers
    ALTER COLUMN failed_password_attempts TYPE INTEGER
    USING failed_password_attempts::INTEGER;
