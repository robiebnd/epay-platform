CREATE SCHEMA IF NOT EXISTS epay_admin;
CREATE SCHEMA IF NOT EXISTS epay_reporting;
CREATE TABLE epay_admin.actions (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 action_reference VARCHAR(80) NOT NULL UNIQUE,
 actor_id UUID,
 action VARCHAR(100) NOT NULL,
 resource_type VARCHAR(80) NOT NULL,
 resource_id UUID,
 reason VARCHAR(500),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE TABLE epay_reporting.report_runs (
 id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
 report_reference VARCHAR(80) NOT NULL UNIQUE,
 report_type VARCHAR(80) NOT NULL,
 period_start TIMESTAMPTZ NOT NULL,
 period_end TIMESTAMPTZ NOT NULL,
 status VARCHAR(30) NOT NULL,
 generated_at TIMESTAMPTZ,
 storage_reference VARCHAR(500)
);