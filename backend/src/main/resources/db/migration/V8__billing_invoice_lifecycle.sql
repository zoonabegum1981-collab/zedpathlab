ALTER TABLE invoice DROP CONSTRAINT invoice_status_check;
ALTER TABLE invoice ADD CONSTRAINT invoice_status_check CHECK(status IN ('DRAFT','ISSUED','PARTIALLY_PAID','PAID'));
ALTER TABLE invoice ADD COLUMN issued_at TIMESTAMPTZ;
ALTER TABLE invoice_payment ADD COLUMN tenant_id UUID REFERENCES lab_tenant(id);
ALTER TABLE invoice_payment ADD COLUMN currency CHAR(3) NOT NULL DEFAULT 'INR';
UPDATE invoice_payment p SET tenant_id=i.tenant_id,currency=i.currency FROM invoice i WHERE p.invoice_id=i.id;
ALTER TABLE invoice_payment ALTER COLUMN tenant_id SET NOT NULL;
ALTER TABLE invoice_line RENAME TO invoice_item;
