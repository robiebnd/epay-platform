CREATE SCHEMA IF NOT EXISTS epay_integration;
CREATE TABLE epay_integration.providers (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 provider_code VARCHAR(60) NOT NULL UNIQUE,
 provider_name VARCHAR(160) NOT NULL,
 provider_type VARCHAR(50) NOT NULL,
 base_url VARCHAR(500),
 status VARCHAR(30) NOT NULL,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE epay_integration.provider_transactions (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 provider_id UUID NOT NULL REFERENCES epay_integration.providers(id),
 internal_reference VARCHAR(120) NOT NULL,
 external_reference VARCHAR(160),
 operation VARCHAR(80) NOT NULL,
 status VARCHAR(40) NOT NULL,
 request_hash VARCHAR(128),
 response_payload JSONB,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE UNIQUE INDEX ux_provider_internal_reference ON epay_integration.provider_transactions(provider_id,internal_reference);