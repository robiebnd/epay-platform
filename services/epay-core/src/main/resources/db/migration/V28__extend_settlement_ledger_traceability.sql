ALTER TABLE epay_settlement.batches
 ADD COLUMN IF NOT EXISTS transaction_id UUID,
 ADD COLUMN IF NOT EXISTS transaction_number VARCHAR(80);
ALTER TABLE epay_settlement.items
 ADD COLUMN IF NOT EXISTS transaction_id UUID;
CREATE INDEX IF NOT EXISTS idx_settlement_batch_transaction ON epay_settlement.batches(transaction_id);
CREATE INDEX IF NOT EXISTS idx_settlement_item_transaction ON epay_settlement.items(transaction_id);
