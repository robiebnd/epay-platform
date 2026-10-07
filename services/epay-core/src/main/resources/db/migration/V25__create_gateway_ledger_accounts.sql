INSERT INTO epay_ledger.accounts(account_number,account_name,account_type,owner_type,owner_id,currency_code,status)
SELECT 'EPAY-GATEWAY-USD','Gateway Clearing USD','ASSET','SYSTEM',NULL,'USD','ACTIVE'
WHERE NOT EXISTS (SELECT 1 FROM epay_ledger.accounts WHERE account_number='EPAY-GATEWAY-USD');