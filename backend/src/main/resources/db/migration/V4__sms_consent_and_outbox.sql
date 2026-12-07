ALTER TABLE patient ADD COLUMN sms_consent BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE patient ADD COLUMN sms_consent_at TIMESTAMPTZ;
CREATE TABLE sms_outbox (
 id UUID PRIMARY KEY,
 tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
 patient_id UUID NOT NULL REFERENCES patient(id),
 event_type VARCHAR(40) NOT NULL,
 destination VARCHAR(20),
 message_body VARCHAR(500) NOT NULL,
 status VARCHAR(20) NOT NULL CHECK (status IN ('SKIPPED','SENT','FAILED')),
 provider_message_id VARCHAR(100),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 sent_at TIMESTAMPTZ,
 failure_code VARCHAR(80)
);
CREATE INDEX idx_sms_outbox_tenant_created ON sms_outbox(tenant_id,created_at DESC);
