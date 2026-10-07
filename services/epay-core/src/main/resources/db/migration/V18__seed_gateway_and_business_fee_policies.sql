INSERT INTO epay_payment.fee_policies
(code,channel,payment_method,currency_code,fixed_fee,percentage_rate,minimum_fee,maximum_fee,tax_rate,active)
SELECT 'GATEWAY_USD','GATEWAY','EPAY_WALLET','USD',0,2.000000,0.25,50.000000,0,TRUE
WHERE NOT EXISTS (SELECT 1 FROM epay_payment.fee_policies WHERE code='GATEWAY_USD');

INSERT INTO epay_payment.fee_policies
(code,channel,payment_method,currency_code,fixed_fee,percentage_rate,minimum_fee,maximum_fee,tax_rate,active)
SELECT 'PAYOUT_USD','PAYOUT','EPAY_WALLET','USD',0,1.000000,0.50,25.000000,0,TRUE
WHERE NOT EXISTS (SELECT 1 FROM epay_payment.fee_policies WHERE code='PAYOUT_USD');