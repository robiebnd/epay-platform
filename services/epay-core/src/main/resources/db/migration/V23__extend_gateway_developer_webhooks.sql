CREATE TABLE epay_gateway.payment_links (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 link_reference VARCHAR(80) NOT NULL UNIQUE,
 merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
 amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
 currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
 description VARCHAR(255),
 status VARCHAR(30) NOT NULL,
 checkout_reference VARCHAR(80),
 expires_at TIMESTAMPTZ,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE epay_gateway.api_keys (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
 key_reference VARCHAR(80) NOT NULL UNIQUE,
 secret_hash VARCHAR(255) NOT NULL,
 environment VARCHAR(20) NOT NULL,
 status VARCHAR(30) NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 last_used_at TIMESTAMPTZ
);
CREATE TABLE epay_gateway.webhook_secrets (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 merchant_id UUID NOT NULL REFERENCES epay_merchant.merchants(id),
 endpoint VARCHAR(500) NOT NULL,
 secret_hash VARCHAR(255) NOT NULL,
 status VARCHAR(30) NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);