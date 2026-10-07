CREATE SCHEMA IF NOT EXISTS epay_risk;
CREATE SCHEMA IF NOT EXISTS epay_aml;

CREATE TABLE epay_risk.risk_cases (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    case_reference VARCHAR(80) NOT NULL UNIQUE,
    subject_type VARCHAR(30) NOT NULL,
    subject_id UUID NOT NULL,
    transaction_id UUID,
    risk_score NUMERIC(8,4) NOT NULL DEFAULT 0,
    risk_level VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    reason_code VARCHAR(80),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at TIMESTAMPTZ
);

CREATE TABLE epay_risk.transaction_rules (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    rule_code VARCHAR(80) NOT NULL UNIQUE,
    description VARCHAR(255) NOT NULL,
    threshold_amount NUMERIC(20,6),
    currency_code VARCHAR(3),
    velocity_count INTEGER,
    velocity_window_minutes INTEGER,
    action VARCHAR(30) NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE epay_aml.alerts (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    alert_reference VARCHAR(80) NOT NULL UNIQUE,
    subject_type VARCHAR(30) NOT NULL,
    subject_id UUID NOT NULL,
    transaction_id UUID,
    alert_type VARCHAR(80) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    status VARCHAR(30) NOT NULL,
    details JSONB,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    resolved_at TIMESTAMPTZ
);

CREATE INDEX ix_risk_cases_subject ON epay_risk.risk_cases(subject_type,subject_id,status);
CREATE INDEX ix_aml_alerts_subject ON epay_aml.alerts(subject_type,subject_id,status);