CREATE SCHEMA IF NOT EXISTS epay_identity;
CREATE SCHEMA IF NOT EXISTS epay_customer;
CREATE SCHEMA IF NOT EXISTS epay_kyc;
CREATE SCHEMA IF NOT EXISTS epay_wallet;
CREATE SCHEMA IF NOT EXISTS epay_ledger;
CREATE SCHEMA IF NOT EXISTS epay_payment;
CREATE SCHEMA IF NOT EXISTS epay_audit;

CREATE TABLE epay_identity.users (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_number VARCHAR(32) NOT NULL UNIQUE,
    user_type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_login_at TIMESTAMPTZ
);

CREATE TABLE epay_identity.credentials (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES epay_identity.users(id),
    credential_type VARCHAR(30) NOT NULL,
    credential_hash VARCHAR(255) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_used_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX ux_identity_credentials_user_type
    ON epay_identity.credentials(user_id, credential_type);

CREATE TABLE epay_identity.devices (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES epay_identity.users(id),
    device_identifier VARCHAR(255) NOT NULL,
    device_fingerprint VARCHAR(255),
    platform VARCHAR(30),
    model VARCHAR(120),
    os_version VARCHAR(80),
    app_version VARCHAR(80),
    trusted BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL,
    first_seen_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    last_seen_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_identity.sessions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES epay_identity.users(id),
    device_id UUID REFERENCES epay_identity.devices(id),
    session_reference VARCHAR(100) NOT NULL UNIQUE,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ NOT NULL,
    revoked_at TIMESTAMPTZ,
    last_activity_at TIMESTAMPTZ
);

CREATE TABLE epay_customer.customers (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL UNIQUE REFERENCES epay_identity.users(id),
    customer_number VARCHAR(32) NOT NULL UNIQUE,
    first_name VARCHAR(100) NOT NULL,
    middle_name VARCHAR(100),
    last_name VARCHAR(100) NOT NULL,
    date_of_birth DATE,
    nationality VARCHAR(3),
    country_of_residence VARCHAR(3),
    status VARCHAR(30) NOT NULL,
    risk_level VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_customer.contacts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id UUID NOT NULL REFERENCES epay_customer.customers(id),
    contact_type VARCHAR(30) NOT NULL,
    contact_value VARCHAR(255) NOT NULL,
    verified BOOLEAN NOT NULL DEFAULT FALSE,
    primary_contact BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_customer.addresses (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    customer_id UUID NOT NULL REFERENCES epay_customer.customers(id),
    address_type VARCHAR(30) NOT NULL,
    line_1 VARCHAR(255) NOT NULL,
    line_2 VARCHAR(255),
    city VARCHAR(120),
    province VARCHAR(120),
    country VARCHAR(3) NOT NULL,
    postal_code VARCHAR(30),
    latitude NUMERIC(10,7),
    longitude NUMERIC(10,7),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_kyc.kyc_profiles (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    subject_type VARCHAR(30) NOT NULL,
    subject_id UUID NOT NULL,
    kyc_level VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    risk_rating VARCHAR(30) NOT NULL,
    verification_provider VARCHAR(80),
    verified_at TIMESTAMPTZ,
    reviewed_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_kyc.kyc_documents (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    kyc_profile_id UUID NOT NULL REFERENCES epay_kyc.kyc_profiles(id),
    document_type VARCHAR(50) NOT NULL,
    document_reference VARCHAR(255) NOT NULL,
    storage_reference VARCHAR(255),
    country VARCHAR(3),
    issued_at DATE,
    expires_at DATE,
    verification_status VARCHAR(30) NOT NULL,
    verified_at TIMESTAMPTZ,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_wallet.currencies (
    code VARCHAR(3) PRIMARY KEY,
    numeric_code VARCHAR(3),
    name VARCHAR(80) NOT NULL,
    minor_units SMALLINT NOT NULL CHECK (minor_units >= 0 AND minor_units <= 6),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_wallet.wallets (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    wallet_number VARCHAR(40) NOT NULL UNIQUE,
    owner_type VARCHAR(30) NOT NULL,
    owner_id UUID NOT NULL,
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    wallet_type VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    closed_at TIMESTAMPTZ,
    CONSTRAINT ux_wallet_owner_currency UNIQUE(owner_type, owner_id, currency_code)
);

CREATE TABLE epay_wallet.wallet_balances (
    wallet_id UUID PRIMARY KEY REFERENCES epay_wallet.wallets(id),
    ledger_balance NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (ledger_balance >= 0),
    available_balance NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (available_balance >= 0),
    held_balance NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (held_balance >= 0),
    pending_balance NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (pending_balance >= 0),
    version BIGINT NOT NULL DEFAULT 0,
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT ck_wallet_available_total CHECK (available_balance + held_balance <= ledger_balance + pending_balance)
);

CREATE TABLE epay_ledger.accounts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    account_number VARCHAR(40) NOT NULL UNIQUE,
    account_name VARCHAR(160) NOT NULL,
    account_type VARCHAR(30) NOT NULL,
    owner_type VARCHAR(30),
    owner_id UUID,
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    status VARCHAR(30) NOT NULL,
    parent_account_id UUID REFERENCES epay_ledger.accounts(id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_ledger.transactions (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    transaction_number VARCHAR(50) NOT NULL UNIQUE,
    transaction_type VARCHAR(40) NOT NULL,
    external_reference VARCHAR(120),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    completed_at TIMESTAMPTZ
);

CREATE TABLE epay_ledger.journal_entries (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    journal_number VARCHAR(50) NOT NULL UNIQUE,
    transaction_id UUID NOT NULL REFERENCES epay_ledger.transactions(id),
    reference VARCHAR(120),
    description VARCHAR(255),
    status VARCHAR(30) NOT NULL,
    entry_type VARCHAR(40) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    posted_at TIMESTAMPTZ,
    created_by UUID
);

CREATE TABLE epay_ledger.journal_lines (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    journal_entry_id UUID NOT NULL REFERENCES epay_ledger.journal_entries(id),
    ledger_account_id UUID NOT NULL REFERENCES epay_ledger.accounts(id),
    direction VARCHAR(10) NOT NULL CHECK (direction IN ('DEBIT','CREDIT')),
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    line_reference VARCHAR(120),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_payment.payments (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    payment_number VARCHAR(50) NOT NULL UNIQUE,
    transaction_id UUID NOT NULL REFERENCES epay_ledger.transactions(id),
    payer_type VARCHAR(30) NOT NULL,
    payer_id UUID NOT NULL,
    payee_type VARCHAR(30) NOT NULL,
    payee_id UUID NOT NULL,
    amount NUMERIC(20,6) NOT NULL CHECK (amount > 0),
    currency_code VARCHAR(3) NOT NULL REFERENCES epay_wallet.currencies(code),
    fee_amount NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (fee_amount >= 0),
    tax_amount NUMERIC(20,6) NOT NULL DEFAULT 0 CHECK (tax_amount >= 0),
    total_amount NUMERIC(20,6) NOT NULL CHECK (total_amount > 0),
    channel VARCHAR(30) NOT NULL,
    payment_method VARCHAR(30) NOT NULL,
    status VARCHAR(30) NOT NULL,
    reference VARCHAR(120),
    description VARCHAR(255),
    idempotency_key VARCHAR(255) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ,
    completed_at TIMESTAMPTZ
);

CREATE UNIQUE INDEX ux_payment_idempotency ON epay_payment.payments(payer_id, idempotency_key);

CREATE TABLE epay_payment.idempotency_keys (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    owner_id UUID NOT NULL,
    key VARCHAR(255) NOT NULL,
    request_hash VARCHAR(128) NOT NULL,
    response_reference VARCHAR(120),
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    expires_at TIMESTAMPTZ,
    CONSTRAINT ux_idempotency_owner_key UNIQUE(owner_id,key)
);

CREATE TABLE epay_audit.events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    event_id UUID NOT NULL UNIQUE DEFAULT gen_random_uuid(),
    actor_type VARCHAR(30) NOT NULL,
    actor_id UUID,
    action VARCHAR(80) NOT NULL,
    resource_type VARCHAR(80) NOT NULL,
    resource_id UUID,
    before_hash VARCHAR(128),
    after_hash VARCHAR(128),
    ip_address INET,
    device_id UUID,
    correlation_id UUID,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_audit.outbox_events (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    aggregate_type VARCHAR(80) NOT NULL,
    aggregate_id UUID NOT NULL,
    event_type VARCHAR(120) NOT NULL,
    payload JSONB NOT NULL,
    status VARCHAR(30) NOT NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    published_at TIMESTAMPTZ,
    retry_count INTEGER NOT NULL DEFAULT 0
);

INSERT INTO epay_wallet.currencies(code,numeric_code,name,minor_units,status)
VALUES ('USD','840','US Dollar',2,'ACTIVE')
ON CONFLICT (code) DO NOTHING;
