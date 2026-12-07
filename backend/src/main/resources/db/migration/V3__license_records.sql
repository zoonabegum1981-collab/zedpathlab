CREATE TABLE license_record (
 id UUID PRIMARY KEY,
 tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
 plan VARCHAR(20) NOT NULL CHECK (plan IN ('STARTER','PROFESSIONAL','ENTERPRISE')),
 term VARCHAR(20) NOT NULL CHECK (term IN ('TRIAL','MONTHLY','YEARLY','LIFETIME')),
 status VARCHAR(20) NOT NULL CHECK (status IN ('ACTIVE','REVOKED','EXPIRED')),
 issued_at TIMESTAMPTZ NOT NULL,
 expires_at TIMESTAMPTZ,
 license_key TEXT NOT NULL,
 signature TEXT NOT NULL,
 created_by UUID REFERENCES app_user(id)
);
CREATE INDEX idx_license_tenant_status ON license_record(tenant_id,status,issued_at DESC);
