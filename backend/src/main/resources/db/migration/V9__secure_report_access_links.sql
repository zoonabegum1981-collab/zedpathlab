CREATE TABLE report_access_token (
 id UUID PRIMARY KEY,
 tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
 patient_id UUID NOT NULL REFERENCES patient(id),
 order_id UUID NOT NULL REFERENCES lab_order(id),
 token_hash CHAR(64) NOT NULL UNIQUE,
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 expires_at TIMESTAMPTZ NOT NULL,
 used_at TIMESTAMPTZ,
 revoked_at TIMESTAMPTZ
);
CREATE INDEX idx_report_access_order ON report_access_token(tenant_id,order_id,created_at DESC);
