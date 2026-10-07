INSERT INTO epay_wallet.currencies(code,numeric_code,name,minor_units,status)
VALUES ('ZWG','924','Zimbabwe Gold',2,'ACTIVE')
ON CONFLICT (code) DO NOTHING;

CREATE TABLE IF NOT EXISTS epay_wallet.fx_rates (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 base_currency VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
 quote_currency VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
 rate NUMERIC(20,10) NOT NULL CHECK (rate > 0),
 source VARCHAR(80) NOT NULL,
 effective_at TIMESTAMPTZ NOT NULL,
 expires_at TIMESTAMPTZ,
 status VARCHAR(30) NOT NULL,
 UNIQUE(base_currency,quote_currency,effective_at)
);

CREATE TABLE IF NOT EXISTS epay_wallet.regions (
 code VARCHAR(10) PRIMARY KEY,
 name VARCHAR(120) NOT NULL,
 default_currency VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
 status VARCHAR(30) NOT NULL
);

INSERT INTO epay_wallet.regions(code,name,default_currency,status)
VALUES ('ZW','Zimbabwe','ZWG','ACTIVE')
ON CONFLICT (code) DO NOTHING;