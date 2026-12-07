ALTER TABLE app_permission ADD CONSTRAINT app_permission_code_nonblank CHECK (length(trim(code)) > 0);
INSERT INTO app_permission(code,description) VALUES
('BILLING_READ','View laboratory invoices and payments'),
('BILLING_MANAGE','Create invoices, issue invoices and record payments')
ON CONFLICT(code) DO NOTHING;

CREATE TABLE invoice (
 id UUID PRIMARY KEY,
 tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
 patient_id UUID NOT NULL REFERENCES patient(id),
 order_id UUID REFERENCES lab_order(id),
 invoice_number VARCHAR(50) NOT NULL,
 status VARCHAR(20) NOT NULL CHECK (status IN ('DRAFT','ISSUED','PARTIALLY_PAID','PAID','VOID')),
 currency CHAR(3) NOT NULL,
 subtotal NUMERIC(14,2) NOT NULL CHECK (subtotal >= 0),
 tax_amount NUMERIC(14,2) NOT NULL CHECK (tax_amount >= 0),
 total_amount NUMERIC(14,2) NOT NULL CHECK (total_amount >= 0),
 created_by UUID NOT NULL REFERENCES app_user(id),
 created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 issued_at TIMESTAMPTZ,
 UNIQUE(tenant_id,invoice_number),
 UNIQUE(id,tenant_id)
);
CREATE TABLE invoice_item (
 id UUID PRIMARY KEY,
 invoice_id UUID NOT NULL REFERENCES invoice(id) ON DELETE CASCADE,
 description VARCHAR(180) NOT NULL,
 quantity NUMERIC(10,2) NOT NULL CHECK (quantity > 0),
 unit_price NUMERIC(14,2) NOT NULL CHECK (unit_price >= 0),
 line_total NUMERIC(14,2) NOT NULL CHECK (line_total >= 0)
);
CREATE TABLE invoice_payment (
 id UUID PRIMARY KEY,
 tenant_id UUID NOT NULL REFERENCES lab_tenant(id),
 invoice_id UUID NOT NULL,
 amount NUMERIC(14,2) NOT NULL CHECK (amount > 0),
 currency CHAR(3) NOT NULL,
 method VARCHAR(20) NOT NULL CHECK (method IN ('CASH','CARD','BANK_TRANSFER','UPI','OTHER')),
 reference VARCHAR(100),
 received_by UUID NOT NULL REFERENCES app_user(id),
 received_at TIMESTAMPTZ NOT NULL DEFAULT now(),
 FOREIGN KEY(invoice_id,tenant_id) REFERENCES invoice(id,tenant_id)
);
CREATE INDEX idx_invoice_tenant_status ON invoice(tenant_id,status,created_at DESC);
CREATE INDEX idx_invoice_payment_tenant_invoice ON invoice_payment(tenant_id,invoice_id,received_at DESC);
